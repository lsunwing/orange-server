package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色数据权限规则（设计文档 3.8）
 * scope_type：1全部 2本部门及下级 3本部门 4本人 5指定部门
 */
@Data
@TableName("sys_role_data_scope")
public class RoleDataScope {

    private Long id;

    private Long roleId;

    private Integer scopeType;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
