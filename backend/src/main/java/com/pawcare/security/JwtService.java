package com.pawcare.security;

import com.pawcare.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;

/**
 * JWT 签发与校验。
 *
 * 密钥来源（优先级从高到低）：
 * 1. 环境变量 / 配置项 {@code app.jwt.secret}（至少 32 字符，生产环境必须配置）；
 * 2. 本地密钥文件 {@code app.jwt.secret-file}（默认 backend/data/.jwt-secret），
 *    首次启动自动生成随机密钥并持久化，重启后已登录用户不会掉线。
 * 仓库中不再保存任何默认密钥，避免“拿到源码就能伪造管理员令牌”。
 */
@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final int MIN_SECRET_LENGTH = 32;

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.secret-file:./data/.jwt-secret}") String secretFile,
                      @Value("${app.jwt.expiration-ms:7200000}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(resolveSecret(secret, secretFile).getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generate(User user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("nickname", user.getNickname())
                .claim("role", user.getRole())
                .claim("tv", tokenVersionOf(user))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    /** 令牌中记录的“密码版本”，改密/重置/禁用后旧令牌立即失效。 */
    public int tokenVersion(Claims claims) {
        Object value = claims.get("tv");
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static int tokenVersionOf(User user) {
        return user.getTokenVersion() == null ? 0 : user.getTokenVersion();
    }

    private static String resolveSecret(String configured, String secretFile) {
        if (configured != null && !configured.isBlank()) {
            String value = configured.trim();
            if (value.length() < MIN_SECRET_LENGTH) {
                throw new IllegalStateException("app.jwt.secret 长度至少需要 " + MIN_SECRET_LENGTH + " 个字符");
            }
            return value;
        }
        Path path = Paths.get(secretFile).toAbsolutePath().normalize();
        try {
            if (Files.exists(path)) {
                String value = Files.readString(path, StandardCharsets.UTF_8).trim();
                if (value.length() >= MIN_SECRET_LENGTH) {
                    return value;
                }
                log.warn("JWT 密钥文件 {} 内容过短，将重新生成", path);
            }
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            String generated = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, generated, StandardCharsets.UTF_8);
            log.info("已生成本地 JWT 密钥：{}（生产环境请改用 APP_JWT_SECRET 环境变量）", path);
            return generated;
        } catch (IOException ex) {
            throw new IllegalStateException("无法读写 JWT 密钥文件 " + path + "，请配置 APP_JWT_SECRET 环境变量", ex);
        }
    }
}
