package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色指定部门数据范围（scope_type=5 时使用，设计文档 3.9）
 */
@Data
@TableName("sys_role_data_scope_dept")
public class RoleDataScopeDept {

    private Long id;

    private Long roleId;

    private Long deptId;

    private LocalDateTime createdAt;
}
