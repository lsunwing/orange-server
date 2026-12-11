package com.orange.server.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 当前用户有效权限上下文（全局角色 + 当前工作部门角色）
 */
@Data
public class UserPermissionContext {

    private Long userId;

    private Long activeDeptId;

    private List<String> roleCodes = new ArrayList<>();

    /** 1目录 + 2菜单 + 3按钮 + 4接口 全部权限编码 */
    private List<String> permissions = new ArrayList<>();

    private List<String> menus = new ArrayList<>();

    private List<String> buttons = new ArrayList<>();

    private List<String> apis = new ArrayList<>();
}
