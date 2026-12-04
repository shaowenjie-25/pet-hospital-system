package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.BillService;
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
@RequestMapping("/api/bills")
public class BillController {
    private final BillService billService;

    public BillController(BillService billService) {
        this.billService = billService;
    }

    @GetMapping
    public ApiResponse<List<Dtos.BillView>> list(@AuthenticationPrincipal LoginUser user,
                                                 @RequestParam(required = false) String status) {
        return ApiResponse.ok(billService.list(user, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<Dtos.BillView> detail(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        return ApiResponse.ok(billService.detail(user, id));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<Dtos.BillView> pay(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                          @Valid @RequestBody Dtos.PayRequest request) {
        return ApiResponse.ok(billService.pay(user, id, request));
    }

    @PostMapping("/{id}/refund")
    public ApiResponse<Dtos.BillView> refund(@AuthenticationPrincipal LoginUser user, @PathVariable Long id,
                                             @RequestBody(required = false) Dtos.RefundRequest request) {
        return ApiResponse.ok(billService.refund(user, id, request));
    }
}
