package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.service.AdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医生开方时需要读取可选药品，只返回在用药品。
 */
@RestController
@RequestMapping("/api/medicines")
public class MedicineController {
    private final AdminService adminService;

    public MedicineController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public ApiResponse<List<Dtos.MedicineView>> list(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(adminService.medicines(keyword).stream()
                .filter(m -> m.status() != null && m.status() == 1)
                .toList());
    }
}
