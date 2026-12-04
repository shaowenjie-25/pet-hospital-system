package com.pawcare.ws;

import com.pawcare.domain.User;
import com.pawcare.repository.UserRepository;
import com.pawcare.security.JwtService;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final List<String> allowedOrigins;

    public JwtHandshakeInterceptor(JwtService jwtService, UserRepository userRepository,
                                   @Value("${app.cors.allowed-origins:}") String allowedOrigins) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!originAllowed(request)) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
        String token = UriComponentsBuilder.fromUri(request.getURI()).build()
                .getQueryParams().getFirst("token");
        if (token == null || token.isBlank()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            Claims claims = jwtService.parse(token);
            Long userId = Long.valueOf(claims.getSubject());
            User user = userRepository.findById(userId).orElse(null);
            int currentVersion = user == null || user.getTokenVersion() == null ? 0 : user.getTokenVersion();
            if (user == null || user.getStatus() == null || user.getStatus() != 1
                    || jwtService.tokenVersion(claims) != currentVersion) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            attributes.put("userId", user.getId());
            attributes.put("role", user.getRole());
            return true;
        } catch (Exception ex) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    /**
     * 浏览器发起的 WS 握手会带 Origin。只允许同源页面与配置的前端地址，
     * 而不是简单放开成 "*"，避免任意站点借助 token 接收实时消息。
     */
    private boolean originAllowed(ServerHttpRequest request) {
        String origin = request.getHeaders().getOrigin();
        if (origin == null || origin.isBlank()) {
            return true; // 非浏览器客户端（自动化测试、服务端调用）
        }
        if (allowedOrigins.contains("*")) {
            return true;
        }
        if (allowedOrigins.stream().anyMatch(o -> o.equalsIgnoreCase(origin))) {
            return true;
        }
        try {
            URI uri = URI.create(origin);
            String host = request.getHeaders().getFirst("Host");
            if (host != null) {
                String hostName = host.split(":")[0];
                if (hostName.equalsIgnoreCase(uri.getHost())) {
                    return true;
                }
            }
        } catch (IllegalArgumentException ignored) {
            // 非法 Origin 按拒绝处理
        }
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
