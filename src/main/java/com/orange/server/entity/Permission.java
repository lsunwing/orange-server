package com.orange.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 权限资源（设计文档 3.6）：1目录 2菜单 3按钮 4接口
 */
@Data
@TableName("sys_permission")
public class Permission {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId = 0L;

    private String permissionCode;

    private String permissionName;

    private Integer permissionType;

    private String resource;

    private String routePath;

    private String component;

    private String icon;

    private String apiMethod;

    private String apiPath;

    private Integer sort = 0;

    private Integer status = 1;

    private String description;

    @TableField(value = "created_at")
    private LocalDateTime createdAt;

    @TableField(value = "updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
