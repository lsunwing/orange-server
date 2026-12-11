package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 分配用户部门请求
 */
@Data
public class AssignDeptDTO {

    /** 主部门ID，必须包含在 deptIds 中 */
    private Long primaryDeptId;

    private List<Long> deptIds;
}
