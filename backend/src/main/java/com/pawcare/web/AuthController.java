package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<Dtos.AuthView> login(@Valid @RequestBody Dtos.LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/register")
    public ApiResponse<Dtos.AuthView> register(@Valid @RequestBody Dtos.RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @GetMapping("/me")
    public ApiResponse<Dtos.UserView> me(@AuthenticationPrincipal LoginUser user) {
        return ApiResponse.ok(authService.toView(authService.requireUser(user.id())));
    }

    @PutMapping("/profile")
    public ApiResponse<Dtos.UserView> updateProfile(@AuthenticationPrincipal LoginUser user,
                                                    @Valid @RequestBody Dtos.UpdateProfileRequest request) {
        return ApiResponse.ok(authService.updateProfile(user.id(), request));
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal LoginUser user,
                                            @Valid @RequestBody Dtos.ChangePasswordRequest request) {
        authService.changePassword(user.id(), request);
        return ApiResponse.ok(null);
    }
}
