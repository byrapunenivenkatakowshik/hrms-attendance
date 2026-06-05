package com.hrms.controller;

import com.hrms.dto.request.SiteRequest;
import com.hrms.entity.Site;
import com.hrms.service.SiteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sites")
public class SiteController {

    private final SiteService siteService;

    public SiteController(SiteService siteService) {
        this.siteService = siteService;
    }

    @PostMapping
    public ResponseEntity<Site> createSite(@Valid @RequestBody SiteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(siteService.createSite(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Site> getSite(@PathVariable Long id) {
        return ResponseEntity.ok(siteService.getSite(id));
    }

    @GetMapping
    public ResponseEntity<List<Site>> getAllSites() {
        return ResponseEntity.ok(siteService.getAllSites());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deactivateSite(@PathVariable Long id) {
        siteService.deactivateSite(id);
        return ResponseEntity.ok(Map.of("message", "Site deactivated successfully"));
    }
}
