package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户角色关联（设计文档 3.5）。
 * dept_id 是授权上下文，NULL 表示全局角色；用户的部门归属以 sys_user_dept 为准。
 */
@Data
@TableName("sys_user_role")
public class UserRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long roleId;

    private Long deptId;

    private LocalDateTime createdAt;
}
