package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.AppointmentService;
import com.pawcare.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AppointmentController {
    private final AppointmentService appointmentService;
    private final CatalogService catalogService;

    public AppointmentController(AppointmentService appointmentService, CatalogService catalogService) {
        this.appointmentService = appointmentService;
        this.catalogService = catalogService;
    }

    @GetMapping("/appointments")
    public ApiResponse<List<Dtos.AppointmentView>> list(@AuthenticationPrincipal LoginUser user,
                                                        @RequestParam(required = false) String status) {
        return ApiResponse.ok(appointmentService.list(user, status));
    }

    @PostMapping("/appointments")
    public ApiResponse<Dtos.AppointmentView> create(@AuthenticationPrincipal LoginUser user,
                                                    @Valid @RequestBody Dtos.CreateAppointmentRequest request) {
        return ApiResponse.ok(appointmentService.create(user, request));
    }

    @GetMapping("/appointments/{id}")
    public ApiResponse<Dtos.AppointmentView> detail(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.detail(user, id));
    }

    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<Dtos.AppointmentView> cancel(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                                    @RequestBody(required = false) Dtos.CancelRequest request) {
        return ApiResponse.ok(appointmentService.cancel(user, id, request));
    }

    @PostMapping("/appointments/{id}/reschedule")
    public ApiResponse<Dtos.AppointmentView> reschedule(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                                        @Valid @RequestBody Dtos.RescheduleRequest request) {
        return ApiResponse.ok(appointmentService.reschedule(user, id, request));
    }

    @PostMapping("/appointments/{id}/check-in")
    public ApiResponse<Dtos.AppointmentView> checkIn(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.checkIn(user, id));
    }

    @PostMapping("/appointments/{id}/start")
    public ApiResponse<Dtos.AppointmentView> start(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.start(user, id));
    }

    @PostMapping("/appointments/{id}/finish")
    public ApiResponse<Dtos.AppointmentView> finish(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                                    @Valid @RequestBody Dtos.FinishAppointmentRequest request) {
        return ApiResponse.ok(appointmentService.finish(user, id, request));
    }

    @GetMapping("/vet/console")
    public ApiResponse<Dtos.VetConsoleView> console(@AuthenticationPrincipal LoginUser user) {
        return ApiResponse.ok(appointmentService.console(user));
    }

    @GetMapping("/vet/schedules")
    public ApiResponse<List<Dtos.ScheduleView>> mySchedules(@AuthenticationPrincipal LoginUser user) {
        return ApiResponse.ok(catalogService.upcomingForVet(user.id()));
    }
}
