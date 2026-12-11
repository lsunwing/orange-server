package com.orange.server.dto;

import lombok.Data;

import java.util.List;

/**
 * 新增/编辑用户表单
 */
@Data
public class UserFormDTO {

    /** 登录账号 */
    private String username;

    /** 明文密码，仅新增时必填 */
    private String password;

    private String realName;

    private String phone;

    private String email;

    private String avatar;

    /** 1正常 2禁用 3锁定 */
    private Integer status;

    /** 主部门ID，必须包含在 deptIds 中 */
    private Long primaryDeptId;

    /** 所属部门ID列表 */
    private List<Long> deptIds;
}
