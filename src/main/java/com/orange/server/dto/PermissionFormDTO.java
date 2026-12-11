package com.orange.server.dto;

import lombok.Data;

/**
 * 权限资源新增/编辑表单
 */
@Data
public class PermissionFormDTO {

    private Long parentId;

    private String permissionCode;

    private String permissionName;

    /** 1目录 2菜单 3按钮 4接口 */
    private Integer permissionType;

    private String resource;

    private String routePath;

    private String component;

    private String icon;

    private String apiMethod;

    private String apiPath;

    private Integer sort;

    private Integer status;

    private String description;
}
