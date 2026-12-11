package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 部门批量调整（第五阶段）：批量调整多个用户的所属部门。
 * mode=replace 全量替换 / add 追加。
 */
@Data
public class BatchDeptAdjustDTO {

    /** 目标用户ID列表 */
    private List<Long> userIds;

    /** 部门ID列表 */
    private List<Long> deptIds;

    /** 主部门ID（replace 时必填或在 deptIds 中取第一个） */
    private Long primaryDeptId;

    /** replace / add，默认 replace */
    private String mode;
}
