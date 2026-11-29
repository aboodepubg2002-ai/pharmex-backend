package com.example.test1.admin.catalogstudio;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/catalog/entries")
@PreAuthorize("hasAnyRole('PHARMACY','WAREHOUSE','ADMIN')")
public class PublishedCatalogReadController {
    private final AdminCatalogStudioService studio;
    public PublishedCatalogReadController(AdminCatalogStudioService studio){this.studio=studio;}
    @GetMapping public AdminCatalogStudioService.Page list(@RequestParam(defaultValue="") String q,
       @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        return studio.list(q,"PUBLISHED",page,size);
    }
}
