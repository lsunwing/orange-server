package com.orange.server.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.entity.Permission;
import com.orange.server.entity.RolePermission;
import com.orange.server.mapper.PermissionMapper;
import com.orange.server.mapper.RolePermissionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 权限资源与角色权限初始数据（幂等）
 * 目录/菜单/按钮/接口分别编码，前端控显示、后端独立校验接口权限
 */
@Component
public class PermissionSeeder {

    @Autowired
    private PermissionMapper permissionMapper;

    @Autowired
    private RolePermissionMapper rolePermissionMapper;

    // {code, name, type, parentCode, routePath, apiMethod, apiPath, resource, sort}
    private static final Object[][] DEFINITIONS = {
            {"SYS", "系统管理", 1, null, null, null, null, null, 1},

            {"SYS_USER", "用户管理", 2, "SYS", "/system/user", null, null, null, 1},
            {"SYS_DEPT", "部门管理", 2, "SYS", "/system/department", null, null, null, 2},
            {"SYS_ROLE", "角色管理", 2, "SYS", "/system/role", null, null, null, 3},
            {"SYS_PERMISSION", "权限管理", 2, "SYS", "/system/permission", null, null, null, 4},
            {"SYS_AUDIT", "审计日志", 2, "SYS", "/system/audit", null, null, null, 5},

            {"SYS_USER_ADD", "新增用户", 3, "SYS_USER", null, null, null, "user:add", 1},
            {"SYS_USER_EDIT", "编辑用户", 3, "SYS_USER", null, null, null, "user:edit", 2},
            {"SYS_USER_DELETE", "删除用户", 3, "SYS_USER", null, null, null, "user:delete", 3},
            {"SYS_DEPT_ADD", "新增部门", 3, "SYS_DEPT", null, null, null, "dept:add", 1},
            {"SYS_DEPT_EDIT", "编辑部门", 3, "SYS_DEPT", null, null, null, "dept:edit", 2},
            {"SYS_DEPT_DELETE", "删除部门", 3, "SYS_DEPT", null, null, null, "dept:delete", 3},
            {"SYS_ROLE_ADD", "新增角色", 3, "SYS_ROLE", null, null, null, "role:add", 1},
            {"SYS_ROLE_EDIT", "编辑角色", 3, "SYS_ROLE", null, null, null, "role:edit", 2},
            {"SYS_ROLE_DELETE", "删除角色", 3, "SYS_ROLE", null, null, null, "role:delete", 3},
            {"SYS_PERMISSION_ADD", "新增权限", 3, "SYS_PERMISSION", null, null, null, "permission:add", 1},
            {"SYS_PERMISSION_EDIT", "编辑权限", 3, "SYS_PERMISSION", null, null, null, "permission:edit", 2},
            {"SYS_PERMISSION_DELETE", "删除权限", 3, "SYS_PERMISSION", null, null, null, "permission:delete", 3},

            {"API_USER_LIST", "查询用户", 4, "SYS_USER", null, "GET", "/api/users", null, 1},
            {"API_USER_ADD", "新增用户接口", 4, "SYS_USER", null, "POST", "/api/users", null, 2},
            {"API_USER_EDIT", "编辑用户接口", 4, "SYS_USER", null, "PUT", "/api/users", null, 3},
            {"API_USER_DELETE", "删除用户接口", 4, "SYS_USER", null, "DELETE", "/api/users", null, 4},
            {"API_DEPT_LIST", "查询部门", 4, "SYS_DEPT", null, "GET", "/api/departments", null, 1},
            {"API_DEPT_ADD", "新增部门接口", 4, "SYS_DEPT", null, "POST", "/api/departments", null, 2},
            {"API_DEPT_EDIT", "编辑部门接口", 4, "SYS_DEPT", null, "PUT", "/api/departments", null, 3},
            {"API_DEPT_DELETE", "删除部门接口", 4, "SYS_DEPT", null, "DELETE", "/api/departments", null, 4},
            {"API_ROLE_LIST", "查询角色", 4, "SYS_ROLE", null, "GET", "/api/roles", null, 1},
            {"API_ROLE_ADD", "新增角色接口", 4, "SYS_ROLE", null, "POST", "/api/roles", null, 2},
            {"API_ROLE_EDIT", "编辑角色接口", 4, "SYS_ROLE", null, "PUT", "/api/roles", null, 3},
            {"API_ROLE_DELETE", "删除角色接口", 4, "SYS_ROLE", null, "DELETE", "/api/roles", null, 4},
            {"API_PERMISSION_LIST", "查询权限", 4, "SYS_PERMISSION", null, "GET", "/api/permissions", null, 1},
            {"API_PERMISSION_ADD", "新增权限接口", 4, "SYS_PERMISSION", null, "POST", "/api/permissions", null, 2},
            {"API_PERMISSION_EDIT", "编辑权限接口", 4, "SYS_PERMISSION", null, "PUT", "/api/permissions", null, 3},
            {"API_PERMISSION_DELETE", "删除权限接口", 4, "SYS_PERMISSION", null, "DELETE", "/api/permissions", null, 4},

            {"API_AUDIT_OPERATION_LIST", "查询操作日志", 4, "SYS_AUDIT", null, "GET", "/api/audit/operations", null, 1},
            {"API_AUDIT_LOGIN_LIST", "查询登录日志", 4, "SYS_AUDIT", null, "GET", "/api/audit/logins", null, 2}
    };

    public void seed(Map<String, Long> roleIds) {
        Map<String, Long> permissionIds = new HashMap<>();
        for (Object[] def : DEFINITIONS) {
            String code = (String) def[0];
            Permission existing = permissionMapper.selectOne(
                    new LambdaQueryWrapper<Permission>().eq(Permission::getPermissionCode, code));
            if (existing != null) {
                permissionIds.put(code, existing.getId());
                continue;
            }
            Permission permission = new Permission();
            permission.setPermissionCode(code);
            permission.setPermissionName((String) def[1]);
            permission.setPermissionType((Integer) def[2]);
            String parentCode = (String) def[3];
            permission.setParentId(parentCode == null ? 0L : permissionIds.getOrDefault(parentCode, 0L));
            permission.setRoutePath((String) def[4]);
            permission.setApiMethod((String) def[5]);
            permission.setApiPath((String) def[6]);
            permission.setResource((String) def[7]);
            permission.setSort((Integer) def[8]);
            permission.setStatus(1);
            permission.setCreatedAt(LocalDateTime.now());
            permission.setUpdatedAt(LocalDateTime.now());
            permissionMapper.insert(permission);
            permissionIds.put(code, permission.getId());
        }

        // 管理员拥有全部权限；其他角色只读或部分管理权限
        grantAll(roleIds.get("ADMIN"), permissionIds.values());
        grant(roleIds.get("USER"), permissionIds,
                "SYS", "SYS_USER", "SYS_DEPT", "API_USER_LIST", "API_DEPT_LIST");
        grant(roleIds.get("AUDITOR"), permissionIds,
                "SYS", "SYS_USER", "SYS_ROLE", "API_USER_LIST", "API_ROLE_LIST");
        grant(roleIds.get("GUEST"), permissionIds, "SYS", "SYS_USER", "API_USER_LIST");
    }

    private void grantAll(Long roleId, Iterable<Long> permissionIds) {
        if (roleId == null) {
            return;
        }
        for (Long permissionId : permissionIds) {
            grantOne(roleId, permissionId);
        }
    }

    private void grant(Long roleId, Map<String, Long> permissionIds, String... codes) {
        if (roleId == null) {
            return;
        }
        List<String> list = Arrays.asList(codes);
        for (String code : list) {
            Long permissionId = permissionIds.get(code);
            if (permissionId != null) {
                grantOne(roleId, permissionId);
            }
        }
    }

    private void grantOne(Long roleId, Long permissionId) {
        long count = rolePermissionMapper.selectCount(
                new LambdaQueryWrapper<RolePermission>()
                        .eq(RolePermission::getRoleId, roleId)
                        .eq(RolePermission::getPermissionId, permissionId));
        if (count > 0) {
            return;
        }
        RolePermission relation = new RolePermission();
        relation.setRoleId(roleId);
        relation.setPermissionId(permissionId);
        relation.setCreatedAt(LocalDateTime.now());
        rolePermissionMapper.insert(relation);
    }
}
