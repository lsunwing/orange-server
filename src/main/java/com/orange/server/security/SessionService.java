package com.orange.server.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.entity.SysUserSession;
import com.orange.server.mapper.SysUserSessionMapper;
import com.orange.server.service.PermissionCacheService;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 登录会话服务（第四阶段：JWT + Redis + MySQL 三重）。
 *
 * - JWT：无状态令牌，只含 sub(userId) 与 jti(sessionId)，签名校验防篡改。
 * - Redis：auth:session:{jti} 存会话主体（含 activeDeptId），带 TTL。
 * - MySQL sys_user_session：持久化会话记录，供审计与按用户批量失效。
 *
 * Redis 不可用时降级为内存 Map，保证核心鉴权可用（日志告警，不阻断登录）。
 */
@Component
public class SessionService {

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private JwtProperties properties;

    @Autowired
    private RedisTemplate<String, LoginSession> sessionRedisTemplate;

    @Autowired
    private SysUserSessionMapper sessionMapper;

    @Autowired
    private PermissionCacheService permissionCacheService;

    /** Redis 故障时的内存兜底 */
    private final java.util.Map<String, LoginSession> fallback = new java.util.concurrent.ConcurrentHashMap<>();

    public LoginSession create(Long userId, Long activeDeptId) {
        return create(userId, activeDeptId, null, null);
    }

    public LoginSession create(Long userId, Long activeDeptId, String deviceInfo, String ipAddress) {
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        long pver = permissionCacheService.version(userId);
        String token = jwtTokenService.createToken(userId, sessionId, pver);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expires = now.plusSeconds(properties.getJwt().getExpirationMs() / 1000);

        LoginSession session = new LoginSession();
        session.setSessionId(sessionId);
        session.setToken(token);
        session.setUserId(userId);
        session.setActiveDeptId(activeDeptId);
        session.setDeviceInfo(deviceInfo);
        session.setIpAddress(ipAddress);
        session.setCreatedAt(now);
        session.setExpiresAt(expires);

        saveToRedis(session);
        persistSession(session);
        return session;
    }

    /** 解析 JWT 校验签名/过期，再从 Redis 取会话主体 */
    public LoginSession get(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        Claims claims = jwtTokenService.parseSafe(token);
        if (claims == null) {
            return null;
        }
        Long userId = jwtTokenService.getUserId(claims);
        String sessionId = jwtTokenService.getSessionId(claims);
        if (userId == null || sessionId == null) {
            return null;
        }
        LoginSession session = loadFromRedis(sessionId);
        if (session == null || !userId.equals(session.getUserId())) {
            return null;
        }
        // 令牌与会话身份一致，回填 token 供下游使用
        session.setToken(token);
        return session;
    }

    public void remove(String token) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        Claims claims = jwtTokenService.parseSafe(token);
        if (claims == null) {
            return;
        }
        String sessionId = jwtTokenService.getSessionId(claims);
        if (sessionId != null) {
            deleteFromRedis(sessionId);
            deletePersisted(sessionId);
        }
    }

    /** 用户禁用/删除/重置密码时使该用户全部会话失效 */
    public void removeByUser(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            List<SysUserSession> records = sessionMapper.selectList(
                    new LambdaQueryWrapper<SysUserSession>().eq(SysUserSession::getUserId, userId));
            for (SysUserSession record : records) {
                deleteFromRedis(record.getTokenId());
            }
        } catch (Exception ignored) {
            // 数据库异常时仍尝试清理内存兜底
        }
        try {
            sessionMapper.delete(
                    new LambdaQueryWrapper<SysUserSession>().eq(SysUserSession::getUserId, userId));
        } catch (Exception ignored) {
        }
        fallback.entrySet().removeIf(e -> userId.equals(e.getValue().getUserId()));
    }

    public void setActiveDept(String token, Long deptId) {
        if (token == null || deptId == null) {
            return;
        }
        Claims claims = jwtTokenService.parseSafe(token);
        if (claims == null) {
            return;
        }
        String sessionId = jwtTokenService.getSessionId(claims);
        LoginSession session = sessionId == null ? null : loadFromRedis(sessionId);
        if (session == null) {
            session = fallback.get(sessionId);
        }
        if (session != null) {
            session.setActiveDeptId(deptId);
            saveToRedis(session);
        }
    }

    /** 刷新令牌：校验旧 token 有效，会话存在则签发新 token 并续期 */
    public LoginSession refresh(String token) {
        LoginSession session = get(token);
        if (session == null) {
            return null;
        }
        long pver = permissionCacheService.version(session.getUserId());
        String newToken = jwtTokenService.createToken(session.getUserId(), session.getSessionId(), pver);
        session.setToken(newToken);
        saveToRedis(session);
        updatePersistedExpiry(session);
        return session;
    }

    private String key(String sessionId) {
        return properties.getSession().getKeyPrefix() + sessionId;
    }

    private void saveToRedis(LoginSession session) {
        try {
            long ttl = properties.getSession().getTtlSeconds();
            sessionRedisTemplate.opsForValue().set(key(session.getSessionId()), session, ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            fallback.put(session.getSessionId(), session);
        }
    }

    private LoginSession loadFromRedis(String sessionId) {
        try {
            return sessionRedisTemplate.opsForValue().get(key(sessionId));
        } catch (Exception e) {
            return fallback.get(sessionId);
        }
    }

    private void deleteFromRedis(String sessionId) {
        if (sessionId == null) {
            return;
        }
        try {
            sessionRedisTemplate.delete(key(sessionId));
        } catch (Exception ignored) {
        }
        fallback.remove(sessionId);
    }

    private void persistSession(LoginSession session) {
        try {
            SysUserSession record = new SysUserSession();
            record.setUserId(session.getUserId());
            record.setTokenId(session.getSessionId());
            record.setDeviceInfo(session.getDeviceInfo());
            record.setIpAddress(session.getIpAddress());
            record.setExpiresAt(session.getExpiresAt());
            record.setCreatedAt(session.getCreatedAt());
            sessionMapper.insert(record);
        } catch (Exception ignored) {
            // 持久化失败不影响登录主流程
        }
    }

    private void updatePersistedExpiry(LoginSession session) {
        try {
            LocalDateTime expires = LocalDateTime.now().plusSeconds(properties.getJwt().getExpirationMs() / 1000);
            session.setExpiresAt(expires);
            SysUserSession record = sessionMapper.selectOne(
                    new LambdaQueryWrapper<SysUserSession>().eq(SysUserSession::getTokenId, session.getSessionId()));
            if (record != null) {
                record.setExpiresAt(expires);
                sessionMapper.updateById(record);
            }
        } catch (Exception ignored) {
        }
    }

    private void deletePersisted(String sessionId) {
        try {
            sessionMapper.delete(
                    new LambdaQueryWrapper<SysUserSession>().eq(SysUserSession::getTokenId, sessionId));
        } catch (Exception ignored) {
        }
    }

    public static String extractToken(String authorization) {
        if (authorization == null || authorization.trim().isEmpty()) {
            return null;
        }
        String value = authorization.trim();
        return value.startsWith("Bearer ") ? value.substring(7).trim() : value;
    }
}
