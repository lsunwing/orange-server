package com.orange.server.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 角色数据权限回显
 */
@Data
public class RoleDataScopeVO {

    private Long roleId;

    private Integer scopeType;

    private String description;

    private List<Long> deptIds = new ArrayList<>();
}
