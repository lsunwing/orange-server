package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户登录会话（sys_user_session 表），持久化会话用于审计与批量失效。
 */
@Data
@TableName("sys_user_session")
public class SysUserSession {

    private Long id;
    private Long userId;
    private String tokenId;
    private String deviceInfo;
    private String ipAddress;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
