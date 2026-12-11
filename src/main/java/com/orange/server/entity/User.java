package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户（设计文档 3.1）
 */
@Data
@TableName("sys_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录账号，唯一 */
    private String username;

    /** BCrypt 哈希，禁止序列化到前端 */
    @JsonIgnore
    private String password;

    /** 真实姓名 */
    private String realName;

    private String phone;

    private String email;

    private String avatar;

    /** 主部门ID，与 sys_user_dept.is_primary 同步维护 */
    private Long primaryDeptId;

    /** 1正常 2禁用 3锁定 */
    private Integer status = 1;

    private LocalDateTime lastLoginTime;

    @TableField(value = "created_at")
    private LocalDateTime createdAt;

    @TableField(value = "updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
