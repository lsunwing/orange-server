package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 权限批量配置（第五阶段）：一次为多个角色配置权限。
 * mode=replace 全量覆盖 / add 追加 / remove 移除。
 */
@Data
public class BatchRolePermissionDTO {

    /** 目标角色ID列表 */
    private List<Long> roleIds;

    /** 权限ID列表 */
    private List<Long> permissionIds;

    /** replace / add / remove，默认 replace */
    private String mode;
}
