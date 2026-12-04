package com.pawcare.web;

import com.pawcare.common.ApiResponse;
import com.pawcare.security.LoginUser;
import com.pawcare.service.MessageService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public ApiResponse<List<Dtos.MessageView>> list(@AuthenticationPrincipal LoginUser user,
                                                    @RequestParam(required = false) String type) {
        return ApiResponse.ok(messageService.list(user.id(), type));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unread(@AuthenticationPrincipal LoginUser user) {
        return ApiResponse.ok(Map.of("count", messageService.unread(user.id())));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> read(@AuthenticationPrincipal LoginUser user, @PathVariable Long id) {
        messageService.markRead(user.id(), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> readAll(@AuthenticationPrincipal LoginUser user) {
        messageService.markAllRead(user.id());
        return ApiResponse.ok(null);
    }
}
