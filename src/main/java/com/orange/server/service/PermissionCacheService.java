package com.orange.server.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.server.dto.UserPermissionContext;
import com.orange.server.mapper.PermissionGrantMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 权限缓存与版本号失效（设计文档第七章）。
 *
 * - 缓存 key：auth:perm:{userId}:{deptKey}:{version}，deptKey=0 表示全局/无部门；
 * - 版本号：auth:user:{userId}:pver，授权变更时 INCR，旧 key 自然失效；
 * - 角色维度失效：维护 auth:role:{roleId}:users 集合，改角色权限时取出关联用户逐个 bump。
 *
 * Redis 异常时降级为实时计算，不影响鉴权正确性。
 */
@Service
public class PermissionCacheService {

    private static final Logger log = LoggerFactory.getLogger(PermissionCacheService.class);

    private static final String PERM_PREFIX = "auth:perm:";
    private static final String VER_PREFIX = "auth:user:";
    private static final String VER_SUFFIX = ":pver";
    private static final String ROLE_USERS_PREFIX = "auth:role:";
    private static final String ROLE_USERS_SUFFIX = ":users";
    private static final long CACHE_TTL_SECONDS = 3600L;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PermissionCalculationService calculationService;

    @Autowired
    private PermissionGrantMapper permissionGrantMapper;

    /** 获取权限：优先读缓存，未命中则计算并缓存 */
    public UserPermissionContext get(Long userId, Long activeDeptId) {
        long version = version(userId);
        String key = permKey(userId, activeDeptId, version);
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                UserPermissionContext cached = objectMapper.readValue(json, UserPermissionContext.class);
                if (cached != null) {
                    return cached;
                }
            }
        } catch (Exception e) {
            log.warn("读取权限缓存失败，降级实时计算: {}", e.getMessage());
        }
        UserPermissionContext context = calculationService.calculate(userId, activeDeptId);
        cache(key, context);
        trackUserRole(userId);
        return context;
    }

    /** 当前权限版本号（供 JWT claim 使用） */
    public long version(Long userId) {
        try {
            String v = redis.opsForValue().get(VER_PREFIX + userId + VER_SUFFIX);
            return v == null ? 0L : Long.parseLong(v);
        } catch (Exception e) {
            return 0L;
        }
    }

    /** 角色权限/数据范围变更：使所有拥有该角色的用户缓存失效 */
    public void invalidateRole(Long roleId) {
        if (roleId == null) {
            return;
        }
        try {
            Set<String> users = redis.opsForSet().members(ROLE_USERS_PREFIX + roleId + ROLE_USERS_SUFFIX);
            if (users != null) {
                for (String u : users) {
                    try {
                        invalidateUser(Long.valueOf(u));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            log.warn("按角色失效缓存失败: {}", e.getMessage());
        }
        // 兜底：直接查数据库里拥有该角色的用户，确保缓存集合缺失时也能失效
        try {
            List<Long> userIds = permissionGrantMapper.findUserIdsByRoleId(roleId);
            if (userIds != null) {
                for (Long userId : userIds) {
                    invalidateUser(userId);
                }
            }
        } catch (Exception e) {
            log.warn("按角色查询用户失效缓存失败: {}", e.getMessage());
        }
    }

    /** 全局失效：部门组织调整影响所有用户的数据范围/权限，逐个递增版本 */
    public void invalidateAllUsers() {
        try {
            List<Long> userIds = permissionGrantMapper.findAllUserIds();
            if (userIds != null) {
                for (Long userId : userIds) {
                    invalidateUser(userId);
                }
            }
        } catch (Exception e) {
            log.warn("全局权限缓存失效失败: {}", e.getMessage());
        }
    }

    /** 使指定用户的权限缓存失效（递增版本号） */
    public void invalidateUser(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            redis.opsForValue().increment(VER_PREFIX + userId + VER_SUFFIX);
        } catch (Exception e) {
            log.warn("权限缓存版本号递增失败 userId={}: {}", userId, e.getMessage());
        }
    }

    /** 记录用户-角色关联，供 invalidateRole 使用 */
    private void trackUserRole(Long userId) {
        try {
            List<Long> roleIds = permissionGrantMapper.findRoleIdsByUserId(userId);
            for (Long roleId : roleIds) {
                redis.opsForSet().add(ROLE_USERS_PREFIX + roleId + ROLE_USERS_SUFFIX, String.valueOf(userId));
            }
        } catch (Exception ignored) {
        }
    }

    private void cache(String key, UserPermissionContext context) {
        try {
            String json = objectMapper.writeValueAsString(context);
            redis.opsForValue().set(key, json, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入权限缓存失败: {}", e.getMessage());
        }
    }

    private String permKey(Long userId, Long activeDeptId, long version) {
        return PERM_PREFIX + userId + ":" + (activeDeptId == null ? 0 : activeDeptId) + ":" + version;
    }
}
