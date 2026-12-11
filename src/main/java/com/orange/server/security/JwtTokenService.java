package com.orange.server.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 令牌服务（设计文档 5.3）
 * 只承载基本身份：sub=userId、jti=sessionId、iat、exp、iss。
 * 菜单/角色/数据权限不放入 JWT，授权变更可即时生效。
 */
@Component
public class JwtTokenService {

    @Autowired
    private JwtProperties properties;

    private Key signingKey() {
        String secret = properties.getJwt().getSecret();
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(secret);
        } catch (Exception e) {
            bytes = secret.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        if (bytes.length < 32) {
            bytes = java.util.Arrays.copyOf(
                    java.util.Arrays.copyOf(bytes, 32), 32);
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    /** 生成访问令牌：jti 作为会话ID，关联 Redis 会话（不带权限版本） */
    public String createToken(Long userId, String sessionId) {
        return createToken(userId, sessionId, 0L);
    }

    /** 生成访问令牌：附带权限版本号 pver，授权变更后 token 版本落后可触发缓存重算 */
    public String createToken(Long userId, String sessionId, long permissionVersion) {
        long now = System.currentTimeMillis();
        long exp = now + properties.getJwt().getExpirationMs();
        Map<String, Object> claims = new HashMap<>();
        claims.put("sid", sessionId);
        claims.put("pver", permissionVersion);
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(String.valueOf(userId))
                .setId(sessionId)
                .setIssuer(properties.getJwt().getIssuer())
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(exp))
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析并校验签名/过期，返回 claims；无效抛出 JwtException */
    public Claims parse(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /** 安全解析：无效返回 null */
    public Claims parseSafe(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            return parse(token);
        } catch (ExpiredJwtException e) {
            return null;
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public Long getUserId(Claims claims) {
        if (claims == null || claims.getSubject() == null) {
            return null;
        }
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String getSessionId(Claims claims) {
        return claims == null ? null : claims.getId();
    }

    public long getPermissionVersion(Claims claims) {
        if (claims == null || claims.get("pver") == null) {
            return 0L;
        }
        Object v = claims.get("pver");
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    public long getExpirationMs() {
        return properties.getJwt().getExpirationMs();
    }
}
