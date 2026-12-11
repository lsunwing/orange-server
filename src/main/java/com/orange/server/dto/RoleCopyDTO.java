package com.orange.server.dto;

import lombok.Data;

/**
 * 角色复制（第五阶段）：基于已有角色生成新角色。
 */
@Data
public class RoleCopyDTO {

    /** 新角色编码 */
    private String roleCode;

    /** 新角色名称 */
    private String roleName;

    /** 描述 */
    private String description;

    /** 是否复制功能权限 */
    private Boolean copyPermissions = true;

    /** 是否复制数据权限 */
    private Boolean copyDataScope = true;
}
