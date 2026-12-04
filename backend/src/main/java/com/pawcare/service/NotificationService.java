package com.pawcare.service;

import com.pawcare.ws.WsSessionRegistry;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class NotificationService {
    private final WsSessionRegistry registry;

    public NotificationService(WsSessionRegistry registry) {
        this.registry = registry;
    }

    public void push(Long userId, Object payload) {
        registry.sendToUser(userId, payload);
    }

    public void broadcast(String role, Object payload) {
        registry.broadcastRole(role, payload);
    }

    public void ping(Long userId) {
        push(userId, Map.of("type", "UNREAD", "at", System.currentTimeMillis()));
    }
}
