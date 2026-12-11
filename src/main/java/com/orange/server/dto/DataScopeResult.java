package com.orange.server.dto;

import lombok.Data;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 数据范围计算结果（设计文档 6.2）。
 * all=true 表示全部；否则 departmentIds 与 selfOnly 取并集；三者都为空表示默认拒绝。
 */
@Data
public class DataScopeResult {

    /** 是否全部数据 */
    private boolean all = false;

    /** 允许访问的部门ID（已展开“本部门及下级”） */
    private Set<Long> departmentIds = new LinkedHashSet<>();

    /** 是否仅本人数据（sys_user 表按 id 匹配；业务表按 created_by 匹配） */
    private boolean selfOnly = false;

    /** 当前用户ID */
    private Long userId;

    public boolean isEmpty() {
        return !all && departmentIds.isEmpty() && !selfOnly;
    }
}
