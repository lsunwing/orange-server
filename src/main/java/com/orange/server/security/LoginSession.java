package com.orange.server.security;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录会话：Redis 存储值 + sys_user_session 持久化记录。
 * activeDeptId 决定部门维度角色是否生效。
 */
@Data
public class LoginSession implements Serializable {

    private static final long serialVersionUID = 1L;

    /** JWT 的 jti，会话唯一标识 */
    private String sessionId;

    /** 完整 JWT 令牌 */
    private String token;

    private Long userId;

    /** 当前工作部门，决定部门维度角色是否生效 */
    private Long activeDeptId;

    private String deviceInfo;

    private String ipAddress;

    private LocalDateTime createdAt;

    private LocalDateTime expiresAt;
}
