package com.example.test1.admin.catalog;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequestMapping("/api/admin/catalog")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogueController {
    private final AdminCatalogueService service;
    private final OfficialCatalogRecordRepository records;

    public AdminCatalogueController(AdminCatalogueService service, OfficialCatalogRecordRepository records) {
        this.service = service;
        this.records = records;
    }

    @PostMapping(value="/preview", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminCatalogueDTO.Preview preview(@RequestPart("file") MultipartFile file) {
        return service.preview(file);
    }

    @PostMapping(value="/import", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminCatalogueDTO.ImportResult upload(@RequestPart("file") MultipartFile file) {
        return service.importFile(file);
    }

    @PostMapping("/publish")
    public AdminCatalogueDTO.PublishResult publish() {
        return service.publishNextBatch();
    }

    @GetMapping("/summary")
    public AdminCatalogueDTO.Summary summary() { return service.summary(); }

    @GetMapping("/issues")
    public List<AdminCatalogueDTO.Issue> issues() {
        return records.findByReviewStatusOrderBySourceProductIdAsc(
            "REVIEW_REQUIRED", PageRequest.of(0, 30)
        ).stream().map(r -> new AdminCatalogueDTO.Issue(
            r.getSourceProductId(), r.getName(), r.getCompanyAsPublished(),
            r.getStrengthAsPublished(), r.getPackAsPublished(), r.getReviewStatus()
        )).toList();
    }
}
