package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户部门关联（设计文档 3.3），支持一人多部门
 */
@Data
@TableName("sys_user_dept")
public class UserDept {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long deptId;

    /** 是否主部门：1是 0否 */
    private Integer isPrimary = 0;

    @TableField(value = "created_at")
    private LocalDateTime createdAt;
}
