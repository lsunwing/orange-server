package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 配置角色权限：permissionIds 为全量权限ID列表
 */
@Data
public class RolePermissionDTO {

    private List<Long> permissionIds;
}
