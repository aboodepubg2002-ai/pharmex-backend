package com.example.test1.admin.settings;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/public/app-settings")
public class PublicAppSettingsController {
    private final AdminSettingsService settings;
    public PublicAppSettingsController(AdminSettingsService settings){this.settings=settings;}
    @GetMapping public Map<String,String> read(){return settings.read();}
}
