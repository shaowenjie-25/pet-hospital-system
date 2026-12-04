package com.pawcare.config;

import com.pawcare.ws.JwtHandshakeInterceptor;
import com.pawcare.ws.PawCareWsHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final PawCareWsHandler handler;
    private final JwtHandshakeInterceptor interceptor;

    public WebSocketConfig(PawCareWsHandler handler, JwtHandshakeInterceptor interceptor) {
        this.handler = handler;
        this.interceptor = interceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws")
                .addInterceptors(interceptor)
                // 真正的来源校验在 JwtHandshakeInterceptor（同源 + 配置白名单），
                // 这里放开给 Spring 只为兼容反向代理与局域网 IP 访问。
                .setAllowedOriginPatterns("*");
    }
}
