package com.example.test1.admin.catalogstudio;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/catalog-studio")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogStudioController {
    private final AdminCatalogStudioService service;
    private final AdminCatalogPublishService publisher;
    public AdminCatalogStudioController(AdminCatalogStudioService service, AdminCatalogPublishService publisher){this.service=service;this.publisher=publisher;}

    /** One page per transaction. The Flutter admin repeats until remaining == 0. */
    @PostMapping("/publish/batch")
    public AdminCatalogPublishService.PublishBatchResult publishBatch(Authentication a){
        return publisher.publishNextBatch(a);
    }
    @GetMapping public AdminCatalogStudioService.Page list(@RequestParam(defaultValue="") String q,
            @RequestParam(defaultValue="ALL") String status,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        return service.list(q,status,page,size);
    }
    @GetMapping("/stats") public AdminCatalogStudioService.Stats stats(){return service.stats();}
    @GetMapping("/columns") public List<AdminCatalogStudioService.Column> columns(){return service.columns();}
    @PutMapping("/columns") public AdminCatalogStudioService.Column setColumn(Authentication a,
            @RequestBody AdminCatalogStudioService.Column column){return service.upsertColumn(a,column);}
    @GetMapping("/items/{id}") public AdminCatalogStudioService.Entry get(@PathVariable String id){return service.get(id);}
    @PostMapping("/items") public AdminCatalogStudioService.Entry create(Authentication a,
            @RequestBody Map<String,Object> item){return service.save(a,null,item);}
    @PutMapping("/items/{id}") public AdminCatalogStudioService.Entry save(Authentication a,
            @PathVariable String id,@RequestBody Map<String,Object> item){return service.save(a,id,item);}
    @PostMapping(value="/import/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminCatalogStudioService.ImportPreview preview(@RequestPart("file") MultipartFile file){
        return service.preview(file);
    }
    @PostMapping(value="/import/commit",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminCatalogStudioService.ImportDone commit(Authentication a,@RequestPart("file") MultipartFile file){
        return service.commit(a,file);
    }
}
