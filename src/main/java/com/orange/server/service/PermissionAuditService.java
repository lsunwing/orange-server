package com.orange.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.server.entity.SysOperationLog;
import com.orange.server.mapper.SysOperationLogMapper;
import com.orange.server.security.CurrentUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/**
 * 权限变更审计（第五阶段）：记录角色权限、数据范围、用户授权等变更的前后值。
 * 复用 sys_operation_log 表，module 固定为“权限变更”，便于在审计页面集中追溯。
 */
@Service
public class PermissionAuditService {

    public static final String MODULE = "权限变更";

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    /** 记录一次权限变更（在业务成功后调用） */
    public void record(String operation, String targetId, Object before, Object after) {
        SysOperationLog entity = new SysOperationLog();
        CurrentUser currentUser = CurrentUser.get();
        if (currentUser != null) {
            entity.setOperatorId(currentUser.getUserId());
            entity.setOperatorName(currentUser.getUsername());
        }
        entity.setModule(MODULE);
        entity.setOperation(operation);
        entity.setTargetId(targetId == null ? null : truncate(targetId));
        entity.setBeforeValue(toJson(before));
        entity.setAfterValue(toJson(after));
        entity.setSuccess(1);
        entity.setOperatedAt(LocalDateTime.now());

        HttpServletRequest request = currentRequest();
        if (request != null) {
            entity.setRequestUri(truncate(request.getRequestURI()));
            entity.setIpAddress(truncate(clientIp(request)));
        }
        operationLogMapper.insert(entity);
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            return truncate(json);
        } catch (JsonProcessingException e) {
            return truncate(String.valueOf(value));
        }
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes) {
            return ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 2000 ? value.substring(0, 2000) : value;
    }
}
