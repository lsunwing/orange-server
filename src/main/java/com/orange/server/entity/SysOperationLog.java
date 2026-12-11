package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 操作审计日志（sys_operation_log） */
@Data
@TableName("sys_operation_log")
public class SysOperationLog {

    private Long id;
    private Long operatorId;
    private String operatorName;
    private String module;
    private String operation;
    private String method;
    private String requestUri;
    private String ipAddress;
    private String targetId;
    private String beforeValue;
    private String afterValue;
    private Integer success;
    private String errorMsg;
    private Long costMs;
    private LocalDateTime operatedAt;
}
