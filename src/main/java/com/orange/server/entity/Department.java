package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织部门（设计文档 3.2）
 */
@Data
@TableName("sys_department")
public class Department {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 上级部门ID，0 表示顶级 */
    private Long parentId = 0L;

    private String deptCode;

    private String deptName;

    /** 部门路径，如 /1/10/101/ */
    private String deptPath;

    private Integer sort = 0;

    private Long leaderUserId;

    /** 1正常 0停用 */
    private Integer status = 1;

    @TableField(value = "created_at")
    private LocalDateTime createdAt;

    @TableField(value = "updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
