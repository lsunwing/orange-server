package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 配置角色数据权限请求（设计文档 4.4）
 */
@Data
public class RoleDataScopeDTO {

    /** 1全部 2本部门及下级 3本部门 4本人 5指定部门 */
    private Integer scopeType;

    /** 仅 scopeType=5 时生效 */
    private List<Long> deptIds;
}
