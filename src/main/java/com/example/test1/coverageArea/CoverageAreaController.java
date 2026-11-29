package com.example.test1.coverageArea;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;

@RestController
@RequestMapping("/api/coverageAreas")
@AllArgsConstructor
public class CoverageAreaController {
    private final CoverageAreaService coverageAreaService;


    @PostMapping
    public CoverageAreaDTO.CoverageAreaResponse createOne(@RequestBody CoverageAreaDTO.CoverageAreaRequset 
        requset){
            CoverageAreaDTO.CoverageAreaResponse coverageArea = coverageAreaService.createOneCoverage(requset);
         return coverageArea;
    }

    @GetMapping("/{id}")
    public CoverageAreaDTO.CoverageAreaResponse getOneCoverage(@PathVariable("id") UUID id){
        return coverageAreaService.getOneCoverage(id);
    }
}
