package com.orange.server.audit;

import com.orange.server.entity.SysLoginLog;
import com.orange.server.mapper.SysLoginLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/** 登录日志服务 */
@Service
public class LoginLogService {

    @Autowired
    private SysLoginLogMapper loginLogMapper;

    public void record(Long userId, String username, Integer loginType, boolean success,
                       String failReason, HttpServletRequest request) {
        try {
            SysLogHolder holder = new SysLogHolder();
            SysLoginLog log = new SysLoginLog();
            log.setUserId(userId);
            log.setUsername(username == null ? "-" : username);
            log.setLoginType(loginType == null ? 1 : loginType);
            log.setStatus(success ? 1 : 0);
            log.setFailReason(failReason);
            log.setLoginTime(LocalDateTime.now());
            if (request != null) {
                log.setIpAddress(holder.clientIp(request));
                log.setDeviceInfo(truncate(request.getHeader("User-Agent")));
            }
            loginLogMapper.insert(log);
        } catch (Exception ignored) {
            // 审计失败不影响登录
        }
    }

    private String truncate(String value) {
        if (value == null) return null;
        return value.length() > 500 ? value.substring(0, 500) : value;
    }

    /** 内联工具：避免重复 IP 解析逻辑 */
    private static class SysLogHolder {
        String clientIp(HttpServletRequest request) {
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
    }
}
