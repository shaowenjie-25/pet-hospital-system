package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.AdminService;
import com.pawcare.service.AppointmentService;
import com.pawcare.service.ClinicTaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;
    private final AppointmentService appointmentService;
    private final ClinicTaskService clinicTaskService;

    public AdminController(AdminService adminService, AppointmentService appointmentService,
                           ClinicTaskService clinicTaskService) {
        this.adminService = adminService;
        this.appointmentService = appointmentService;
        this.clinicTaskService = clinicTaskService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Dtos.DashboardView> dashboard() {
        return ApiResponse.ok(adminService.dashboard());
    }

    /* ---------------- 账号 ---------------- */

    @GetMapping("/users")
    public ApiResponse<List<Dtos.AdminUserView>> users() {
        return ApiResponse.ok(adminService.users());
    }

    @PutMapping("/users/{id}/status")
    public ApiResponse<Dtos.AdminUserView> toggleUser(@PathVariable Long id) {
        return ApiResponse.ok(adminService.toggleUser(id));
    }

    @PutMapping("/users/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody Dtos.ResetPasswordRequest request) {
        adminService.resetPassword(id, request.password());
        return ApiResponse.ok(null);
    }

    /* ---------------- 科室 ---------------- */

    @GetMapping("/departments")
    public ApiResponse<List<Dtos.DepartmentView>> departments() {
        return ApiResponse.ok(adminService.departments());
    }

    @PostMapping("/departments")
    public ApiResponse<Dtos.DepartmentView> createDepartment(@Valid @RequestBody Dtos.DepartmentRequest request) {
        return ApiResponse.ok(adminService.createDepartment(request));
    }

    @PutMapping("/departments/{id}")
    public ApiResponse<Dtos.DepartmentView> updateDepartment(@PathVariable Long id,
                                                             @Valid @RequestBody Dtos.DepartmentRequest request) {
        return ApiResponse.ok(adminService.updateDepartment(id, request));
    }

    @DeleteMapping("/departments/{id}")
    public ApiResponse<Void> deleteDepartment(@PathVariable Long id) {
        adminService.deleteDepartment(id);
        return ApiResponse.ok(null);
    }

    /* ---------------- 医生 ---------------- */

    @GetMapping("/vets")
    public ApiResponse<List<Dtos.VetView>> vets() {
        return ApiResponse.ok(adminService.vets());
    }

    @PostMapping("/vets")
    public ApiResponse<Dtos.VetView> createVet(@Valid @RequestBody Dtos.VetCreateRequest request) {
        return ApiResponse.ok(adminService.createVet(request));
    }

    @PutMapping("/vets/{id}")
    public ApiResponse<Dtos.VetView> updateVet(@PathVariable Long id,
                                               @Valid @RequestBody Dtos.VetUpdateRequest request) {
        return ApiResponse.ok(adminService.updateVet(id, request));
    }

    /* ---------------- 排班 ---------------- */

    @GetMapping("/schedules")
    public ApiResponse<List<Dtos.ScheduleView>> schedules(
            @RequestParam(required = false) Long vetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(adminService.schedules(vetId, from, to));
    }

    @PostMapping("/schedules/generate")
    public ApiResponse<Map<String, Integer>> generateSchedules(@Valid @RequestBody Dtos.ScheduleGenerateRequest request) {
        return ApiResponse.ok(Map.of("created", adminService.generateSchedules(request)));
    }

    @PutMapping("/schedules/{id}")
    public ApiResponse<Dtos.ScheduleView> updateSchedule(@PathVariable Long id,
                                                         @RequestBody Dtos.ScheduleUpdateRequest request) {
        return ApiResponse.ok(adminService.updateSchedule(id, request));
    }

    @DeleteMapping("/schedules/{id}")
    public ApiResponse<Void> deleteSchedule(@PathVariable Long id) {
        adminService.deleteSchedule(id);
        return ApiResponse.ok(null);
    }

    /* ---------------- 药品 ---------------- */

    @GetMapping("/medicines")
    public ApiResponse<List<Dtos.MedicineView>> medicines(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(adminService.medicines(keyword));
    }

    @PostMapping("/medicines")
    public ApiResponse<Dtos.MedicineView> createMedicine(@Valid @RequestBody Dtos.MedicineRequest request) {
        return ApiResponse.ok(adminService.createMedicine(request));
    }

    @PutMapping("/medicines/{id}")
    public ApiResponse<Dtos.MedicineView> updateMedicine(@PathVariable Long id,
                                                         @Valid @RequestBody Dtos.MedicineRequest request) {
        return ApiResponse.ok(adminService.updateMedicine(id, request));
    }

    @DeleteMapping("/medicines/{id}")
    public ApiResponse<Void> deleteMedicine(@PathVariable Long id) {
        adminService.deleteMedicine(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/medicines/{id}/restock")
    public ApiResponse<Dtos.MedicineView> restock(@PathVariable Long id,
                                                  @Valid @RequestBody Dtos.RestockRequest request) {
        return ApiResponse.ok(adminService.restock(id, request.qty()));
    }

    /* ---------------- 公告 ---------------- */

    @GetMapping("/notices")
    public ApiResponse<List<Dtos.NoticeView>> notices() {
        return ApiResponse.ok(adminService.notices());
    }

    @PostMapping("/notices")
    public ApiResponse<Dtos.NoticeView> createNotice(@Valid @RequestBody Dtos.NoticeRequest request) {
        return ApiResponse.ok(adminService.createNotice(request));
    }

    @PutMapping("/notices/{id}")
    public ApiResponse<Dtos.NoticeView> updateNotice(@PathVariable Long id,
                                                     @Valid @RequestBody Dtos.NoticeRequest request) {
        return ApiResponse.ok(adminService.updateNotice(id, request));
    }

    @DeleteMapping("/notices/{id}")
    public ApiResponse<Void> deleteNotice(@PathVariable Long id) {
        adminService.deleteNotice(id);
        return ApiResponse.ok(null);
    }

    /* ---------------- 预约总览 ---------------- */

    @GetMapping("/appointments")
    public ApiResponse<List<Dtos.AppointmentView>> appointments(@AuthenticationPrincipal LoginUser user,
                                                                @RequestParam(required = false) String status) {
        return ApiResponse.ok(appointmentService.list(user, status));
    }

    /* ---------------- 经营报表 ---------------- */

    @GetMapping("/reports")
    public ApiResponse<Dtos.ReportView> report(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(adminService.report(from, to));
    }

    /** 下载 CSV 经营报表（带 UTF-8 BOM，Excel 双击打开不乱码）。 */
    @GetMapping("/reports/export.csv")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Dtos.ReportView report = adminService.report(from, to);
        byte[] body = ("\uFEFF" + adminService.reportCsv(report)).getBytes(StandardCharsets.UTF_8);
        String filename = "pawcare-report-" + report.summary().from() + "_" + report.summary().to() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    /* ---------------- 运维任务（演示 / 手动触发） ---------------- */

    /** 手动执行每日任务：标记爽约、发送就诊与复诊提醒。 */
    @PostMapping("/maintenance/daily-tasks")
    public ApiResponse<Map<String, Integer>> runDailyTasks() {
        return ApiResponse.ok(clinicTaskService.runDailyTasks());
    }
}
