package com.orange.server.dto;

import lombok.Data;

/**
 * 用户角色授权项：deptId 为 null 表示全局角色
 */
@Data
public class UserRoleAssignmentDTO {

    private Long roleId;

    private Long deptId;
}
