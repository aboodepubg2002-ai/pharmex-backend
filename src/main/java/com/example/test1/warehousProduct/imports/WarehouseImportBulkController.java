package com.example.test1.warehousProduct.imports;

import com.example.test1.warehousProduct.imports.WarehouseImportDTO.*;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

/** Bounded staged upload; no stock changes until atomic explicit confirmation. */
@RestController
@RequestMapping("/api/warehouse/imports/bulk")
@PreAuthorize("hasRole('WAREHOUSE')")
public class WarehouseImportBulkController {
    private static final int PART_ROWS = 2500;
    private final WarehouseImportParser parser;
    private final WarehouseImportService service;

    public WarehouseImportBulkController(WarehouseImportParser parser, WarehouseImportService service) {
        this.parser = parser;
        this.service = service;
    }

    public record UploadResponse(String fileName, int totalRows, List<BatchResponse> batches) {}
    public record GroupRequest(List<UUID> batchIds, MappingRequest mapping) {}
    public record ConfirmRequest(List<UUID> batchIds, boolean confirm) {}
    public record ConfirmResponse(int batches, int created, int updated, int reactivated, int ignored) {}

    @PostMapping(value = "/prepare", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public UploadResponse prepare(Authentication auth, @RequestPart("file") MultipartFile file) {
        var parsed = parser.parseLarge(file);
        var rows = parsed.rows();
        var batches = new ArrayList<BatchResponse>();
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("warehouse_import.csv");
        for (int start = 0, index = 0; start < rows.size(); start += PART_ROWS, index++) {
            int end = Math.min(start + PART_ROWS, rows.size());
            var part = new WarehouseImportParser.Parsed(parsed.headers(),
                new ArrayList<>(rows.subList(start, end)));
            batches.add(service.stageParsed(auth.getName(), part, name + " [" + (index + 1) + "]"));
        }
        return new UploadResponse(name, rows.size(), batches);
    }

    @PostMapping("/mapping")
    @Transactional
    public List<BatchResponse> mapAll(Authentication auth, @RequestBody GroupRequest request) {
        var ids = validIds(request == null ? null : request.batchIds());
        if (request.mapping() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing mapping");
        var response = new ArrayList<BatchResponse>();
        for (UUID id : ids) response.add(service.mapping(auth.getName(), id, request.mapping()));
        return response;
    }

    /** ONE DB transaction: if any chunk is invalid or changed, no chunk is committed. */
    @PostMapping("/commit")
    @Transactional
    public ConfirmResponse commitAll(Authentication auth, @RequestBody ConfirmRequest request) {
        if (request == null || !request.confirm())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit confirmation required");
        var ids = validIds(request.batchIds());
        int created = 0, updated = 0, reactivated = 0, ignored = 0;
        for (UUID id : ids) {
            var result = service.commit(auth.getName(), id, new CommitRequest(true));
            created += result.created(); updated += result.updated();
            reactivated += result.reactivated(); ignored += result.ignored();
        }
        return new ConfirmResponse(ids.size(), created, updated, reactivated, ignored);
    }

    private List<UUID> validIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > 20 || ids.stream().anyMatch(Objects::isNull)
              || new HashSet<>(ids).size() != ids.size())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or duplicate import batches");
        return ids;
    }
}
