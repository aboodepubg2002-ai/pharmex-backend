package com.example.test1.admin.catalog;

import com.example.test1.categories.Category;
import com.example.test1.manufacturer.Manufacturer;
import com.example.test1.manufacturer.ManufacturerRepository;
import com.example.test1.product.Product;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class AdminCatalogueService {
    private static final long MAX_BYTES = 8L * 1024 * 1024;
    private static final String DATASET = "ministry_local_2026_snapshot";
    private static final String SOURCE = "https://moh.gov.sy/drugs";
    private static final int PUBLISH_BATCH = 200;
    // Conservative review rule: an explicit bottle volume and the package volume disagree.
    private static final java.util.regex.Pattern VOLUME_STRENGTH = java.util.regex.Pattern.compile(
        "^\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:مل|ML)\\s*$",java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern VOLUME_PACK = java.util.regex.Pattern.compile(
        "FOR\\s*/\\s*(\\d+(?:[.,]\\d+)?)\\s*/\\s*ML\\b",java.util.regex.Pattern.CASE_INSENSITIVE);

    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    private final OfficialCatalogRecordRepository records;
    private final AdminCatalogCategoryRepository categories;
    private final AdminCatalogProductRepository products;
    private final ManufacturerRepository manufacturers;

    public AdminCatalogueService(ObjectMapper mapper, JdbcTemplate jdbc,
            OfficialCatalogRecordRepository records,
            AdminCatalogCategoryRepository categories,
            AdminCatalogProductRepository products,
            ManufacturerRepository manufacturers) {
        this.mapper=mapper; this.jdbc=jdbc; this.records=records;
        this.categories=categories; this.products=products; this.manufacturers=manufacturers;
    }

    private record Item(String id, String recordId, String name, String company, String companyShort,
                        String composition, String strength, String dosageForm, String pack,
                        String hash, String initialStatus) {}
    private record Upload(List<Item> items, String checkedOn,
                          int ready, int needsReview, int duplicateRows, int unspecifiedStrength,
                          int volumeConflicts, int manufacturerCount) {}

    private String text(JsonNode parent, String key) {
        JsonNode n=parent.path(key);
        return n.isNull() || n.isMissingNode() ? "" : n.asString("").trim();
    }
    private String normalize(String s) {
        return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
    private void checkLength(String value, int max, String field, String sourceId) {
        if(value.length()>max) throw new IllegalArgumentException(
                "Field " + field + " too long in ministry record " + sourceId);
    }

    private Upload parse(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES)
            throw new IllegalArgumentException("Upload a nonempty ministry JSON file smaller than 8MB");
        String name=Objects.toString(file.getOriginalFilename(), "");
        if (!name.toLowerCase(Locale.ROOT).endsWith(".json"))
            throw new IllegalArgumentException("Only .json is accepted");
        try (var in = file.getInputStream()) {
            JsonNode root=mapper.readTree(in);
            if (root==null || !root.isObject()) throw new IllegalArgumentException("Invalid JSON root");
            if (!DATASET.equals(text(root,"dataset")) || !SOURCE.equals(text(root,"source")))
                throw new IllegalArgumentException("This is not the DAWAKOM Ministry-only export. Upload the compact official JSON, not the mixed DOCTOR AIC file");
            String checkedOn=text(root,"checked_on");
            LocalDate.parse(checkedOn); // strict valid date, useful for audit
            JsonNode rows=root.path("records");
            if (!rows.isArray() || rows.isEmpty() || rows.size()>20000)
                throw new IllegalArgumentException("Expected 1 to 20000 ministry records");

            List<Item> items = new ArrayList<>(rows.size());
            Set<String> ids = new HashSet<>();
            Set<String> companyLabels = new HashSet<>();
            Map<String,Integer> fingerprintCounts = new HashMap<>();
            int unspecified=0;
            for (JsonNode r:rows) {
                String id=text(r,"source_product_id");
                String recordId=text(r,"record_id");
                if(!id.matches("[0-9]{1,16}") || !recordId.equals("SY-MOH-"+id))
                    throw new IllegalArgumentException("Invalid Ministry identifier " + id);
                if (!ids.add(id)) throw new IllegalArgumentException("Duplicate Ministry source ID: " + id);
                if(!"official".equals(text(r,"source_type")) || !DATASET.equals(text(r,"dataset")))
                    throw new IllegalArgumentException("Non-ministry record found: " + id);
                String nameV=text(r,"name");
                String company=text(r,"company_as_published");
                String companyShort=text(r,"company_ar");
                String composition=text(r,"ingredient_as_published");
                String strength=text(r,"strength_as_published");
                String form=text(r,"form_as_published");
                String pack=text(r,"pack_as_published");
                if (nameV.isBlank() || company.isBlank() || composition.isBlank() || form.isBlank() || pack.isBlank())
                    throw new IllegalArgumentException("Missing required core field in ministry record " + id);
                checkLength(id,64,"source_product_id",id);
                checkLength(recordId,100,"record_id",id);
                checkLength(nameV,255,"name",id);
                checkLength(company,255,"company",id);
                checkLength(companyShort,255,"company_ar",id);
                checkLength(strength,255,"strength",id);
                checkLength(form,255,"dosage_form",id);
                checkLength(pack,512,"pack",id);
                companyLabels.add(company);
                String key=String.join("\u001f",normalize(nameV),normalize(company),normalize(composition),
                                       normalize(strength),normalize(form),normalize(pack));
                fingerprintCounts.merge(key,1,Integer::sum);
                String hash=sha256(String.join("\u001f",nameV,company,companyShort,composition,strength,form,pack));
                if(strength.isBlank() || strength.contains("غير محدد")) unspecified++;
                items.add(new Item(id,recordId,nameV,company,companyShort,composition,strength,form,pack,hash,key));
            }
            int ready=0,review=0,dupes=0,volumeConflicts=0;
            List<Item> classified = new ArrayList<>(items.size());
            for(Item i:items) {
                boolean duplicate=fingerprintCounts.get(i.initialStatus())>1;
                if(duplicate) dupes++;
                boolean conflictingVolume=conflictingExplicitVolume(i.strength(),i.pack());
                if(conflictingVolume) volumeConflicts++;
                boolean questionable=duplicate || conflictingVolume || i.strength().isBlank() || i.strength().contains("غير محدد");
                String status=questionable?"REVIEW_REQUIRED":"READY";
                if(questionable) review++; else ready++;
                classified.add(new Item(i.id(),i.recordId(),i.name(),i.company(),i.companyShort(),
                    i.composition(),i.strength(),i.dosageForm(),i.pack(),i.hash(),status));
            }
            return new Upload(classified,checkedOn,ready,review,dupes,unspecified,volumeConflicts,companyLabels.size());
        } catch (IllegalArgumentException e) { throw e; }
          catch (Exception e) { throw new IllegalArgumentException("Unable to parse ministry JSON: " + e.getMessage(),e); }
    }

    private boolean conflictingExplicitVolume(String strength, String pack) {
        var s=VOLUME_STRENGTH.matcher(strength);
        var p=VOLUME_PACK.matcher(pack);
        if (!s.matches() || !p.find()) return false;
        try {
            double a=Double.parseDouble(s.group(1).replace(',', '.'));
            double b=Double.parseDouble(p.group(1).replace(',', '.'));
            return Double.compare(a,b)!=0;
        } catch (NumberFormatException ex) { return false; }
    }

    private String sha256(String value) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    public AdminCatalogueDTO.Preview preview(MultipartFile file) {
        Upload u=parse(file);
        return new AdminCatalogueDTO.Preview(u.items().size(),u.ready(),u.needsReview(),
          u.duplicateRows(),u.unspecifiedStrength(),u.volumeConflicts(),u.manufacturerCount(),u.checkedOn(),
          List.of("Snapshot: not proof of current stock or individual licence.",
                  "Unspecified strength, duplicate identity and conflicting package volumes are held for review."));
    }

    // Transactional upsert. It never deletes old rows or modifies published products.
    @Transactional
    public AdminCatalogueDTO.ImportResult importFile(MultipartFile file) {
        Upload u=parse(file);
        String latest=jdbc.queryForObject("SELECT MAX(checked_on) FROM official_catalog_record",String.class);
        if (latest != null && u.checkedOn().compareTo(latest) < 0)
            throw new IllegalArgumentException("The uploaded snapshot is older than the latest imported snapshot: " + latest);
        final String sql="""
            INSERT INTO official_catalog_record
              (source_product_id,record_id,name,company_as_published,company_ar,
               ingredient_as_published,strength_as_published,form_as_published,
               pack_as_published,content_hash,review_status,checked_on,updated_at,product_id)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,NULL)
            ON DUPLICATE KEY UPDATE
              review_status = CASE
                WHEN VALUES(review_status)='REVIEW_REQUIRED' THEN 'REVIEW_REQUIRED'
                WHEN product_id IS NOT NULL AND content_hash<>VALUES(content_hash) THEN 'REVIEW_REQUIRED'
                WHEN product_id IS NOT NULL AND content_hash=VALUES(content_hash) THEN 'PUBLISHED'
                ELSE VALUES(review_status) END,
              record_id=VALUES(record_id), name=VALUES(name),
              company_as_published=VALUES(company_as_published),company_ar=VALUES(company_ar),
              ingredient_as_published=VALUES(ingredient_as_published),
              strength_as_published=VALUES(strength_as_published),
              form_as_published=VALUES(form_as_published),
              pack_as_published=VALUES(pack_as_published),
              checked_on=VALUES(checked_on),updated_at=VALUES(updated_at),
              content_hash=VALUES(content_hash)
            """;
        final Instant now=Instant.now();
        List<Item> items=u.items();
        for (int start=0;start<items.size();start+=400) {
            List<Item> batch=items.subList(start,Math.min(start+400,items.size()));
            jdbc.batchUpdate(sql,batch,400,(ps,r)->{
                ps.setString(1,r.id()); ps.setString(2,r.recordId()); ps.setString(3,r.name());
                ps.setString(4,r.company()); ps.setString(5,r.companyShort());
                ps.setString(6,r.composition()); ps.setString(7,r.strength());
                ps.setString(8,r.dosageForm()); ps.setString(9,r.pack());
                ps.setString(10,r.hash()); ps.setString(11,r.initialStatus());
                ps.setString(12,u.checkedOn()); ps.setTimestamp(13,java.sql.Timestamp.from(now));
            });
        }
        return new AdminCatalogueDTO.ImportResult(items.size(),u.ready(),u.needsReview(),u.checkedOn(),
              "Imported into staging. No warehouse price, stock or existing product was changed.");
    }

    @Transactional(readOnly=true)
    public AdminCatalogueDTO.Summary summary() {
        return new AdminCatalogueDTO.Summary(records.count(),records.countByReviewStatus("READY"),
            records.countByReviewStatus("REVIEW_REQUIRED"),records.countByReviewStatus("PUBLISHED"),
            manufacturers.count());
    }

    // Explicit admin action. One request = up to 200 new Products to keep transactions short.
    @Transactional
    public AdminCatalogueDTO.PublishResult publishNextBatch() {
        var batch=records.lockByStatus("READY",PageRequest.of(0,PUBLISH_BATCH));
        if(batch.isEmpty()) return new AdminCatalogueDTO.PublishResult(0,records.countByReviewStatus("READY"),"Nothing ready to publish");

        Category category=categories.findByNameEn("Uncategorized Medicines")
            .orElseGet(()->categories.save(Category.builder()
                .nameAr("أدوية غير مصنفة").nameEn("Uncategorized Medicines")
                .imageUrl("catalogue-unclassified-placeholder")
                .date(Instant.now()).build()));
        Map<String,Manufacturer> companyCache=new HashMap<>();
        for(OfficialCatalogRecord row:batch) {
            Manufacturer m=companyCache.computeIfAbsent(row.getCompanyAsPublished(),name->
                manufacturers.findByOfficialNameAr(name).orElseGet(()->
                    manufacturers.save(Manufacturer.builder().officialNameAr(name)
                        .shortNameAr(row.getCompanyAr()).build())));
            // NEVER update an already linked product here: changed source rows require manual review.
            if(row.getProduct()!=null) {
                row.setReviewStatus("PUBLISHED");
                continue;
            }
            Product p=products.save(Product.builder()
                .nameEn(row.getName()).nameAr(null)
                .composition(row.getIngredientAsPublished())
                .strength(row.getStrengthAsPublished())
                .dosageForm(row.getFormAsPublished())
                .packageDescription(row.getPackAsPublished())
                .manufacturer(m).category(category).active(true)
                .createdAt(Instant.now()).build());
            row.setProduct(p);
            row.setReviewStatus("PUBLISHED");
        }
        records.saveAll(batch);
        return new AdminCatalogueDTO.PublishResult(batch.size(),records.countByReviewStatus("READY"),
             "Products published to the central catalogue; warehouse prices and stock remain independent");
    }
}
