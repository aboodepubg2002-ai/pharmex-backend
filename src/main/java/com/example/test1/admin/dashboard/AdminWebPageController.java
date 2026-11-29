package com.example.test1.admin.dashboard;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** When Flutter build output is copied to resources/static/admin. */
@Controller
public class AdminWebPageController {
    @GetMapping({"/admin", "/admin/"})
    public String index() { return "forward:/admin/index.html"; }
}
