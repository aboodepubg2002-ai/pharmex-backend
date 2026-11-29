package com.example.test1.warehousProduct.imports;

import com.example.test1.product.Product;
import com.example.test1.categories.Category;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import com.example.test1.warehousProduct.inventory.WarehouseInventoryRepository;
import com.example.test1.warehousProduct.imports.WarehouseImportDTO.*;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Persistent preview -> explicit review -> atomic, idempotency-guarded commit.
 * Create Product only for explicitly confirmed new names; stock always stays in warehouse_product.
 */
@Service
public class WarehouseImportService {
    
    private final WarehouseImportRepository repository;
    private final WarehouseInventoryRepository inventory;
    private final WarehouseImportMatcher matcher;
    private final WarehouseImportParser parser;
    private final ObjectMapper mapper;

    public WarehouseImportService(WarehouseImportRepository repository,
            WarehouseInventoryRepository inventory, WarehouseImportMatcher matcher,
            WarehouseImportParser parser, ObjectMapper mapper) {
        this.repository = repository;
        this.inventory = inventory;
        this.matcher = matcher;
        this.parser = parser;
        this.mapper = mapper;
    }

    /** Stage is serialized as JSON; do NOT include untrusted file contents in query strings. */
    public record StageRow(int line, List<String> cells, String chosenProductId,
                           String correctedPrice, Integer correctedQuantity, boolean ignored, String correctedName) {}
    public record StockSnapshot(BigDecimal price, int quantity, boolean active) {}
    public record Stage(List<String> headers, List<StageRow> rows, Mapping mapping,
                        String quantityMode, Map<String, StockSnapshot> inventoryAtUpload,
                        UUID defaultCategoryId, boolean createMissing) {}

    private Warehouse warehouse(String email) {
        if (email == null || email.isBlank()) throw http(HttpStatus.UNAUTHORIZED, "Login required");
        return inventory.findWarehouseForEmail(email)
                .orElseThrow(() -> http(HttpStatus.FORBIDDEN, "Warehouse account required"));
    }

    private WarehouseImportBatch scoped(String email, UUID id, boolean lock) {
        Warehouse wh = warehouse(email);
        WarehouseImportBatch batch = repository.batch(id, lock);
        if (batch == null || !batch.getWarehouse().getId().equals(wh.getId())) {
            throw http(HttpStatus.NOT_FOUND, "Import batch not found");
        }
        return batch;
    }

    @Transactional
    public BatchResponse upload(String email, MultipartFile file) {
        WarehouseImportParser.Parsed parsed = parser.parse(file);
        String sourceName = Optional.ofNullable(file.getOriginalFilename()).orElse("import.csv");
        return stageParsed(email, parsed, sourceName);
    }

    /** Stage one bounded subset; used by segmented upload, never commits inventory. */
    @Transactional
    public BatchResponse stageParsed(String email, WarehouseImportParser.Parsed parsed, String sourceName) {
        Warehouse wh = warehouse(email);
        List<StageRow> rows = parsed.rows().stream()
                .map(r -> new StageRow(r.sourceLine(), r.cells(), null, null, null, false, null)).toList();
        Map<String, StockSnapshot> original = new HashMap<>();
        for (WarehouseProduct listing : repository.warehouseListings(wh.getId())) {
            original.put(listing.getProduct().getId().toString(),
                    new StockSnapshot(listing.getPrice(), listing.getQuantity(), listing.isActive()));
        }
        Stage stage = new Stage(parsed.headers(), rows,
                WarehouseImportMatcher.inferMapping(parsed.headers()), "REPLACE", original, null, false);
        WarehouseImportBatch batch = new WarehouseImportBatch();
        batch.setWarehouse(wh);
        String fileName = sourceName;
        batch.setFileName(fileName.substring(0, Math.min(fileName.length(), 255)));
        write(batch, stage);
        repository.save(batch);
        return preview(batch, stage, 0, 30);
    }

    @Transactional(readOnly = true)
    public CatalogResponse searchCatalog(String email, String search, int page) {
        warehouse(email);
        var products = repository.findCatalog(search, page);
        return new CatalogResponse(products.stream().limit(20)
                .map(p -> new Suggestion(p.getId(), p.getNameAr(), p.getNameEn(), 100)).toList(),
                products.size() > 20);
    }

    @Transactional(readOnly = true)
    public RecentResponse recent(String email) {
        UUID warehouseId = warehouse(email).getId();
        return new RecentResponse(repository.recent(warehouseId).stream()
                .map(b -> new BatchSummary(b.getId(), b.getFileName(), b.getStatus(), b.getCreatedAt()))
                .toList());
    }

    @Transactional(readOnly = true)
    public BatchResponse get(String email, UUID id, int page, int size) {
        WarehouseImportBatch batch = scoped(email, id, false);
        return preview(batch, read(batch), page, size);
    }

    @Transactional
    public BatchResponse mapping(String email, UUID id, MappingRequest request) {
        WarehouseImportBatch batch = scoped(email, id, true);
        checkDraft(batch);
        Stage old = read(batch);
        if (request == null || request.mapping() == null) throw http(HttpStatus.BAD_REQUEST, "Choose a column mapping");
        validateMapping(request.mapping(), old.headers().size());
        String mode = request.quantityMode() == null ? old.quantityMode()
                : request.quantityMode().trim().toUpperCase(Locale.ROOT);
        if (!mode.equals("REPLACE") && !mode.equals("ADD")) throw http(HttpStatus.BAD_REQUEST, "Mode must be REPLACE or ADD");
        UUID categoryId = request.defaultCategoryId() == null ? old.defaultCategoryId() : request.defaultCategoryId();
        boolean createMissing = request.createMissing() == null ? old.createMissing() : request.createMissing();
        if (createMissing && repository.category(categoryId) == null)
            throw http(HttpStatus.BAD_REQUEST, "Choose an existing category for new products");
        Stage updated = new Stage(old.headers(), old.rows(), request.mapping(), mode,
                old.inventoryAtUpload(), categoryId, createMissing);
        write(batch, updated);
        return preview(batch, updated, 0, 30);
    }

    @Transactional
    public BatchResponse correct(String email, UUID id, int rowIndex, RowCorrection correction) {
        WarehouseImportBatch batch = scoped(email, id, true);
        checkDraft(batch);
        Stage old = read(batch);
        if (rowIndex < 0 || rowIndex >= old.rows().size() || correction == null)
            throw http(HttpStatus.BAD_REQUEST, "Invalid row correction");
        List<StageRow> next = new ArrayList<>(old.rows());
        StageRow previous = next.get(rowIndex);
        String idValue = correction.productId() == null ? previous.chosenProductId()
                : correction.productId().trim();
        String priceValue = correction.price() == null ? previous.correctedPrice()
                : correction.price().trim();
        Integer qtyValue = correction.quantity() == null ? previous.correctedQuantity()
                : correction.quantity();
        boolean ignore = correction.ignored() == null ? previous.ignored() : correction.ignored();
        String correctedName = correction.name() == null ? previous.correctedName() : correction.name().trim();
        if (correctedName != null && correctedName.length() > 255)
            throw http(HttpStatus.BAD_REQUEST, "Product name is too long");
        next.set(rowIndex, new StageRow(previous.line(), previous.cells(), idValue,
                priceValue, qtyValue, ignore, correctedName));
        Stage updated = new Stage(old.headers(), next, old.mapping(), old.quantityMode(),
                old.inventoryAtUpload(), old.defaultCategoryId(), old.createMissing());
        write(batch, updated);
        return preview(batch, updated, rowIndex / 30, 30);
    }

    @Transactional
    public CommitResponse commit(String email, UUID id, CommitRequest request) {
        if (request == null || !request.confirm()) throw http(HttpStatus.BAD_REQUEST, "Explicit confirmation required");
        WarehouseImportBatch batch = scoped(email, id, true);
        checkDraft(batch); // retry never applies quantities twice
        Stage stage = read(batch);
        validateMapping(stage.mapping(), stage.headers().size());
        List<RowResponse> analyzed = analyze(stage);
        List<RowResponse> ready = analyzed.stream().filter(r -> r.status().equals("MATCHED") || r.status().equals("NEW")).toList();
        if ((ready.isEmpty() && analyzed.stream().noneMatch(r -> r.status().equals("IGNORED")))
                || analyzed.stream().anyMatch(r -> r.status().equals("ERROR") || r.status().equals("REVIEW"))) {
            throw http(HttpStatus.CONFLICT, "Review or ignore every unmatched/error row before confirming");
        }

        // Same warehouse lock as WarehouseInventoryService.add: avoids concurrent duplicate inserts.
        Warehouse warehouse = inventory.lockWarehouse(batch.getWarehouse().getId());
        if (warehouse == null) throw http(HttpStatus.NOT_FOUND, "Warehouse not found");
        int added = 0, updated = 0, restored = 0;
        Category category = null;
        if (ready.stream().anyMatch(r -> r.status().equals("NEW"))) {
            category = repository.category(stage.defaultCategoryId());
            if (category == null) throw http(HttpStatus.CONFLICT, "Category missing");
        }
        List<RowResponse> ordered = ready.stream()
                .sorted(Comparator.comparing(r -> r.status()+":"+r.matchedProductId()+r.sourceName())).toList();
        // Cached in this transaction to avoid duplicate Products inside one upload.
        Map<String, Product> newByName = new HashMap<>();
        List<Product> currentCatalog = repository.catalog();
        for (RowResponse line : ordered) {
            Product product;
            if (line.status().equals("NEW")) {
                String normalized = WarehouseImportMatcher.normalize(line.sourceName());
                List<Product> now = currentCatalog.stream()
                        .filter(p -> normalized.equals(WarehouseImportMatcher.normalize(p.getNameEn())))
                        .toList();
                if (now.size() > 1) throw http(HttpStatus.CONFLICT, "Ambiguous product name; re-upload to review");
                if (now.isEmpty()) {
                    product = newByName.get(normalized);
                    if (product == null) {
                        product = new Product();
                        product.setNameEn(line.sourceName().trim());
                        String suppliedArabic = optionalColumn(stage, line.rowIndex(), "name_ar", "namear", "الاسمالعربي");
                        // Older databases may require name_ar; reuse the verified English name, never invent Arabic.
                        product.setNameAr(suppliedArabic == null ? line.sourceName().trim() : suppliedArabic);
                        product.setDescriptionAr("");
                        product.setDescriptionEn("");
                        product.setImageUrl("");
                        product.setStrength(optionalColumn(stage, line.rowIndex(), "strength", "العيار", "التركيز"));
                        product.setDosageForm(optionalColumn(stage, line.rowIndex(), "dosage_form", "dosageform", "الشكلالصيدلاني"));
                        product.setPackageDescription(optionalColumn(stage, line.rowIndex(), "packaging", "package", "العبوة"));
                        product.setCategory(category);
                        product.setActive(true);
                        repository.createProduct(product);
                        newByName.put(normalized, product);
                    }
                } else product = now.get(0);
            } else {
                UUID idFromPreview = UUID.fromString(line.matchedProductId());
                product = inventory.findProduct(idFromPreview)
                        .orElseThrow(() -> http(HttpStatus.CONFLICT, "Catalog product was removed"));
            }
            UUID productId = product.getId();
            if (!product.isActive()) throw http(HttpStatus.CONFLICT, "Catalog product is no longer active");
            List<WarehouseProduct> existing = inventory.findListingsByWarehouseAndProduct(warehouse.getId(), productId);
            if (existing.size() > 1) throw http(HttpStatus.CONFLICT, "Duplicate legacy listing; ask admin to reconcile");
            WarehouseProduct listing;
            StockSnapshot previous = stage.inventoryAtUpload().get(productId.toString());
            if (existing.isEmpty() != (previous == null)) {
                throw http(HttpStatus.CONFLICT,
                        "Inventory changed after preview. Upload a fresh file to avoid overwriting orders/changes");
            }
            if (!existing.isEmpty()) {
                WarehouseProduct latest = existing.get(0);
                if (previous == null || latest.getPrice().compareTo(previous.price()) != 0
                        || latest.getQuantity() != previous.quantity()
                        || latest.isActive() != previous.active()) {
                    throw http(HttpStatus.CONFLICT,
                            "Inventory changed after preview. Upload a fresh file");
                }
            }
            if (existing.isEmpty()) {
                listing = new WarehouseProduct();
                listing.setWareHouse(warehouse);
                listing.setProduct(product);
                listing.setActive(true);
                listing.setPrice(line.price());
                listing.setQuantity(line.quantity());
                inventory.persist(listing);
                added++;
            } else {
                listing = inventory.lockListing(existing.get(0).getId());
                if (listing == null) throw http(HttpStatus.CONFLICT, "Listing disappeared");
                boolean wasArchived = !listing.isActive();
                int nextQty;
                if (wasArchived) {
                    // Archived quantity is stale: start a fresh available balance.
                    nextQty = line.quantity();
                } else if (stage.quantityMode().equals("ADD")) {
                    long sum = (long) listing.getQuantity() + line.quantity();
                    if (sum > 1_000_000) throw http(HttpStatus.CONFLICT, "Inventory limit exceeded");
                    nextQty = (int) sum;
                } else {
                    nextQty = line.quantity();
                }
                listing.setQuantity(nextQty);
                listing.setPrice(line.price());
                listing.setActive(true);
                if (wasArchived) restored++; else updated++;
            }
        }
        batch.setStatus("COMMITTED");
        batch.setCommittedAt(Instant.now());
        int ignored = (int) analyzed.stream().filter(r -> r.status().equals("IGNORED")).count();
        return new CommitResponse(batch.getId(), added, updated, restored, ignored, batch.getCommittedAt());
    }

    private BatchResponse preview(WarehouseImportBatch batch, Stage stage, int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw http(HttpStatus.BAD_REQUEST, "Invalid page (size 1..50)");
        List<RowResponse> resolved = analyze(stage);
        int count = resolved.size();
        int start = (int) Math.min((long) page * size, count);
        List<RowResponse> items = resolved.subList(start, Math.min(start + size, count));
        return new BatchResponse(batch.getId(), batch.getFileName(), batch.getStatus(),
                batch.getCreatedAt(), stage.headers(), stage.mapping(), stage.quantityMode(),
                stage.defaultCategoryId(), stage.createMissing(), count, tally(resolved, "MATCHED"),
                tally(resolved, "NEW"), tally(resolved, "REVIEW"),
                tally(resolved, "ERROR"), tally(resolved, "IGNORED"), page, size,
                (long) (page + 1) * size < count, items);
    }

    private int tally(List<RowResponse> rows, String status) {
        return (int) rows.stream().filter(r -> r.status().equals(status)).count();
    }

    private List<RowResponse> analyze(Stage stage) {
        var catalog = new WarehouseImportMatcher.CatalogIndex(repository.catalog());
        List<RowResponse> initial = new ArrayList<>(stage.rows().size());
        for (int i = 0; i < stage.rows().size(); i++) {
            initial.add(analyzeRow(i, stage.rows().get(i), stage, catalog));
        }
        Map<String, Long> duplicates = initial.stream().filter(r -> r.status().equals("MATCHED"))
                .collect(Collectors.groupingBy(RowResponse::matchedProductId, Collectors.counting()));
        Map<String, Long> duplicateNew = initial.stream().filter(r -> r.status().equals("NEW"))
                .collect(Collectors.groupingBy(r -> WarehouseImportMatcher.normalize(r.sourceName()), Collectors.counting()));
        List<RowResponse> result = new ArrayList<>(initial.size());
        for (RowResponse row : initial) {
            if (row.status().equals("MATCHED") && duplicates.getOrDefault(row.matchedProductId(), 0L) > 1) {
                result.add(new RowResponse(row.rowIndex(), row.sourceLine(), row.sourceName(), row.barcode(),
                        row.rawPrice(), row.rawQuantity(), row.matchedProductId(), row.matchedName(),
                        "ERROR", "DUPLICATE", "Same catalog product appears more than once; ignore duplicate rows",
                        row.price(), row.quantity(), false, row.suggestions()));
            } else if (row.status().equals("NEW") && duplicateNew.getOrDefault(
                    WarehouseImportMatcher.normalize(row.sourceName()), 0L) > 1) {
                result.add(new RowResponse(row.rowIndex(), row.sourceLine(), row.sourceName(), row.barcode(),
                        row.rawPrice(), row.rawQuantity(), "", row.matchedName(), "ERROR", "DUPLICATE",
                        "Same new name appears more than once", row.price(), row.quantity(), false, List.of()));
            } else result.add(row);
        }
        return result;
    }

    private RowResponse analyzeRow(int index, StageRow row, Stage stage,
                                   WarehouseImportMatcher.CatalogIndex catalog) {
        Mapping mapping = stage.mapping();
        String rawName = row.correctedName() == null ? field(row, mapping == null ? null : mapping.name())
                : row.correctedName().trim();
        String barcode = field(row, mapping == null ? null : mapping.barcode());
        String sourceId = field(row, mapping == null ? null : mapping.productId());
        String rawPrice = row.correctedPrice() != null && !row.correctedPrice().isBlank()
                ? row.correctedPrice() : field(row, mapping == null ? null : mapping.price());
        String rawQty = row.correctedQuantity() != null ? row.correctedQuantity().toString()
                : field(row, mapping == null ? null : mapping.quantity());
        if (row.ignored()) return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                null, "IGNORED", "", "Row excluded by warehouse", null, null, true, List.of());
        if (mapping == null) {
            return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                    null, "ERROR", "MAP_COLUMNS", "Choose column mapping or edit missing values",
                    null, null, false, List.of());
        }
        BigDecimal price;
        Integer quantity;
        try {
            price = matcher.price(rawPrice);
            quantity = matcher.quantity(rawQty);
        } catch (IllegalArgumentException error) {
            return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                    null, "ERROR", "BAD_NUMBER", error.getMessage(), null, null, false, List.of());
        }

        Product selected = null;
        String manual = row.chosenProductId();
        String idText = manual != null && !manual.isBlank() ? manual : sourceId;
        if (!idText.isBlank()) {
            try { selected = catalog.byId(UUID.fromString(idText)); }
            catch (IllegalArgumentException error) {
                return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                        null, "ERROR", "BAD_PRODUCT_ID", "Product ID must be a DAWAKOM UUID", price, quantity, false, List.of());
            }
            if (selected == null) return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                    null, "ERROR", "MISSING_PRODUCT_ID", "Catalog product is missing or disabled", price, quantity, false, List.of());
        } else if (!rawName.isBlank()) {
            List<Product> matches = catalog.exact(rawName);
            if (matches.size() == 1) selected = matches.get(0);
            else {
                if (matches.isEmpty() && stage.createMissing() && stage.defaultCategoryId() != null) {
                    String name = rawName.trim();
                    if (name.length() < 3 || name.length() > 255 || name.contains("[FORMULA_NOT_ALLOWED]") || name.startsWith("="))
                        return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                                null, "ERROR", "INVALID_NAME", "Name must be 3..255 characters", price, quantity, false, List.of());
                    return new RowResponse(index, row.line(), rawName, barcode, rawPrice, rawQty,
                            "", name, "NEW", "", "Will create product after confirmation", price, quantity, false, List.of());
                }
                List<Suggestion> suggestions = matches.size() > 1
                        ? matches.stream().limit(3).map(p -> new Suggestion(p.getId(), p.getNameAr(), p.getNameEn(), 100)).toList()
                        : catalog.suggest(rawName);
                return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                        null, "REVIEW", matches.size() > 1 ? "AMBIGUOUS" : "UNMATCHED",
                        matches.size() > 1 ? "More than one catalog item has this name; select the correct product"
                                : "No exact catalog match; review suggestions or search manually",
                        price, quantity, false, suggestions);
            }
        } else {
            return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                    null, "REVIEW", "NO_NAME", barcode.isBlank()
                            ? "No product name or ID supplied" : "Barcode is not indexed in Product yet; select the catalog item manually",
                    price, quantity, false, List.of());
        }
        return answer(index, row.line(), rawName, barcode, rawPrice, rawQty,
                selected, "MATCHED", "", manual != null && !manual.isBlank()
                        ? "Manually matched to catalog" : "Exact catalog match",
                price, quantity, false, List.of());
    }

    private RowResponse answer(int index, int line, String rawName, String barcode,
            String rawPrice, String rawQty, Product product, String status, String issueCode,
            String message, BigDecimal price, Integer quantity, boolean ignored, List<Suggestion> suggestions) {
        return new RowResponse(index, line, rawName, barcode, rawPrice, rawQty,
                product == null ? "" : product.getId().toString(),
                product == null ? "" : product.getNameEn(), status, issueCode, message,
                price, quantity, ignored, suggestions);
    }

    private String optionalColumn(Stage stage, int rowIndex, String... keys) {
        for (int i=0; i<stage.headers().size(); i++) {
            String head = WarehouseImportMatcher.normalize(stage.headers().get(i)).replace(" ", "");
            for (String key : keys) {
                if (head.equals(WarehouseImportMatcher.normalize(key).replace(" ", ""))) {
                    String value = field(stage.rows().get(rowIndex), i);
                    return value.isBlank() ? null : value.substring(0,Math.min(255,value.length()));
                }
            }
        }
        return null;
    }

    private String field(StageRow row, Integer index) {
        if (index == null || index < 0 || index >= row.cells().size()) return "";
        return row.cells().get(index).trim();
    }

    private void validateMapping(Mapping mapping, int columns) {
        if (mapping == null) throw http(HttpStatus.BAD_REQUEST, "Mapping missing");
        for (Integer index : List.of(
                mapping.productId() == null ? -1 : mapping.productId(),
                mapping.name() == null ? -1 : mapping.name(),
                mapping.barcode() == null ? -1 : mapping.barcode(),
                mapping.price() == null ? -1 : mapping.price(),
                mapping.quantity() == null ? -1 : mapping.quantity())) {
            if (index < -1 || index >= columns) throw http(HttpStatus.BAD_REQUEST, "Invalid column mapping");
        }
        // Missing columns are allowed at the mapping stage. Every row must still have
        // valid name/ID, price and quantity (file or explicit correction) before commit.
        Set<Integer> indexes = new HashSet<>();
        for (Integer index : List.of(mapping.productId() == null ? -1 : mapping.productId(),
                mapping.name() == null ? -1 : mapping.name(),
                mapping.barcode() == null ? -1 : mapping.barcode(),
                mapping.price() == null ? -1 : mapping.price(),
                mapping.quantity() == null ? -1 : mapping.quantity())) {
            if (index >= 0 && !indexes.add(index))
                throw http(HttpStatus.BAD_REQUEST, "Do not map two fields to one column");
        }
    }

    private Stage read(WarehouseImportBatch batch) {
        try { return mapper.readValue(batch.getStageJson(), Stage.class); }
        catch (JacksonException e) {
    throw new RuntimeException(e);
}
    }

    private void write(WarehouseImportBatch batch, Stage stage) {
        try { batch.setStageJson(mapper.writeValueAsString(stage)); }
        catch (JacksonException e) {
    throw new RuntimeException(e);
}
    }

    private void checkDraft(WarehouseImportBatch batch) {
        if (!batch.getStatus().equals("DRAFT")) throw http(HttpStatus.CONFLICT, "Import was already committed");
    }
    private ResponseStatusException http(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }
}
