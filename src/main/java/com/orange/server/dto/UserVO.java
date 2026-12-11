package com.orange.server.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户列表展示对象：用户主表 + 关联部门/角色名称
 */
@Data
public class UserVO {

    private Long id;

    private String username;

    private String realName;

    private String phone;

    private String email;

    private String avatar;

    private Long primaryDeptId;

    /** 1正常 2禁用 3锁定 */
    private Integer status;

    /** 所属部门名称，多个用顿号分隔 */
    private String deptNames;

    /** 已分配角色名称，多个用顿号分隔；角色授权在第二阶段启用 */
    private String roleNames;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
