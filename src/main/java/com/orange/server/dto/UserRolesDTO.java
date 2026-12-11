package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户角色分配请求（全量替换）
 */
@Data
public class UserRolesDTO {

    private List<UserRoleAssignmentDTO> assignments;
}
