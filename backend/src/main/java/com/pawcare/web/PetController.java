package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.AppointmentService;
import com.pawcare.service.PetService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pets")
public class PetController {
    private final PetService petService;
    private final AppointmentService appointmentService;

    public PetController(PetService petService, AppointmentService appointmentService) {
        this.petService = petService;
        this.appointmentService = appointmentService;
    }

    @GetMapping
    public ApiResponse<List<Dtos.PetView>> list(@AuthenticationPrincipal LoginUser user) {
        return ApiResponse.ok(petService.list(user));
    }

    @GetMapping("/{id}")
    public ApiResponse<Dtos.PetView> detail(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        return ApiResponse.ok(petService.detail(user, id));
    }

    @PostMapping
    public ApiResponse<Dtos.PetView> create(@AuthenticationPrincipal LoginUser user,
                                            @Valid @RequestBody Dtos.PetRequest request) {
        return ApiResponse.ok(petService.create(user, request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Dtos.PetView> update(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                            @Valid @RequestBody Dtos.PetRequest request) {
        return ApiResponse.ok(petService.update(user, id, request));
    }

    @GetMapping("/{id}/history")
    public ApiResponse<List<Dtos.AppointmentView>> history(@AuthenticationPrincipal LoginUser user,
                                                           @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.petHistory(user, id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> remove(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        petService.remove(user, id);
        return ApiResponse.ok(null);
    }
}
