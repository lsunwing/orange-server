package com.orange.server.dto;

import lombok.Data;

/**
 * 用户角色授权回显
 */
@Data
public class UserRoleVO {

    private Long id;

    private Long roleId;

    private String roleCode;

    private String roleName;

    /** null 表示全局角色 */
    private Long deptId;

    private String deptName;
}
