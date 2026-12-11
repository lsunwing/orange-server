package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 登录日志（sys_login_log） */
@Data
@TableName("sys_login_log")
public class SysLoginLog {

    private Long id;
    private Long userId;
    private String username;
    private String ipAddress;
    private String deviceInfo;
    private Integer loginType;
    private Integer status;
    private String failReason;
    private LocalDateTime loginTime;
}
