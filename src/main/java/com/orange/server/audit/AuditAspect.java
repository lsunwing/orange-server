package com.orange.server.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.server.entity.SysOperationLog;
import com.orange.server.mapper.SysOperationLogMapper;
import com.orange.server.security.CurrentUser;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 操作审计切面：拦截 @AuditLog 方法，异步氛围同步落库（失败不影响业务）。
 */
@Aspect
@Component
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        boolean success = true;
        String errorMsg = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable ex) {
            success = false;
            errorMsg = truncate(ex.getMessage());
            throw ex;
        } finally {
            try {
                record(pjp, auditLog, result, success, errorMsg, System.currentTimeMillis() - start);
            } catch (Exception e) {
                log.warn("记录操作审计日志失败: {}", e.getMessage());
            }
        }
    }

    private void record(ProceedingJoinPoint pjp, AuditLog auditLog, Object result,
                        boolean success, String errorMsg, long costMs) {
        SysOperationLog entity = new SysOperationLog();
        CurrentUser currentUser = CurrentUser.get();
        if (currentUser != null) {
            entity.setOperatorId(currentUser.getUserId());
            entity.setOperatorName(currentUser.getUsername());
        }

        entity.setModule(auditLog.module());
        entity.setOperation(auditLog.operation());
        entity.setSuccess(success ? 1 : 0);
        entity.setErrorMsg(errorMsg);
        entity.setCostMs(costMs);
        entity.setOperatedAt(LocalDateTime.now());

        MethodSignature signature = (MethodSignature) pjp.getSignature();
        Method method = signature.getMethod();
        entity.setMethod(method.getDeclaringClass().getSimpleName() + "." + method.getName());

        Object[] args = pjp.getArgs();
        String[] paramNames = signature.getParameterNames();
        // 目标ID
        String target = extractTarget(auditLog.targetParam(), paramNames, args);
        entity.setTargetId(target);
        // 请求参数摘要（排除大对象敏感字段由调用方控制）
        entity.setAfterValue(truncate(toJson(args)));

        HttpServletRequest request = currentRequest();
        if (request != null) {
            entity.setRequestUri(truncate(request.getRequestURI()));
            entity.setIpAddress(truncate(clientIp(request)));
        }
        operationLogMapper.insert(entity);
    }

    private String extractTarget(String targetParam, String[] paramNames, Object[] args) {
        if (targetParam == null || targetParam.trim().isEmpty() || paramNames == null) {
            // 默认取名为 id 的参数
            targetParam = "id";
        }
        for (int i = 0; i < paramNames.length; i++) {
            if (targetParam.equals(paramNames[i]) && i < args.length && args[i] != null) {
                return truncate(String.valueOf(args[i]));
            }
        }
        return null;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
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
