package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.service.CatalogService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/departments")
    public ApiResponse<List<Dtos.DepartmentView>> departments() {
        return ApiResponse.ok(catalogService.departments());
    }

    @GetMapping("/vets")
    public ApiResponse<List<Dtos.VetView>> vets(@RequestParam(required = false) Long deptId) {
        return ApiResponse.ok(catalogService.vets(deptId));
    }

    @GetMapping("/vets/{id}")
    public ApiResponse<Dtos.VetView> vet(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.vet(id));
    }

    @GetMapping("/vets/{id}/schedules")
    public ApiResponse<List<Dtos.ScheduleView>> schedules(@PathVariable Long id,
                                                         @RequestParam(required = false)
                                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                         LocalDate from,
                                                         @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(catalogService.schedules(id, from, days));
    }

    @GetMapping("/notices")
    public ApiResponse<List<Dtos.NoticeView>> notices() {
        return ApiResponse.ok(catalogService.notices());
    }
}
