package com.orange.server.controller;

import com.orange.server.audit.AuditLog;
import com.orange.server.dto.BatchRolePermissionDTO;
import com.orange.server.dto.RoleCopyDTO;
import com.orange.server.dto.RoleDataScopeDTO;
import com.orange.server.dto.RolePermissionDTO;
import com.orange.server.dto.StatusDTO;
import com.orange.server.entity.Role;
import com.orange.server.mapper.PermissionGrantMapper;
import com.orange.server.service.PermissionAuditService;
import com.orange.server.service.PermissionCacheService;
import com.orange.server.service.RoleDataScopeService;
import com.orange.server.service.RolePermissionService;
import com.orange.server.service.RoleService;
import com.orange.server.service.SystemBatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 角色管理接口（设计文档 4.4）
 */
@RestController
@RequestMapping("/api/roles")
@CrossOrigin
public class RoleController {

    @Autowired
    private RoleService roleService;

    @Autowired
    private RolePermissionService rolePermissionService;

    @Autowired
    private PermissionGrantMapper permissionGrantMapper;

    @Autowired
    private RoleDataScopeService roleDataScopeService;

    @Autowired
    private PermissionCacheService permissionCacheService;

    @Autowired
    private SystemBatchService systemBatchService;

    @Autowired
    private PermissionAuditService permissionAuditService;

    @PreAuthorize("hasAuthority('API_ROLE_LIST')")
    @GetMapping
    public Map<String, Object> list(
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        List<Role> roles = roleService.findAll();
        if (roleName != null && !roleName.trim().isEmpty()) {
            roles = roles.stream()
                    .filter(role -> role.getRoleName() != null && role.getRoleName().contains(roleName.trim()))
                    .collect(Collectors.toList());
        }
        if (status != null) {
            roles = roles.stream().filter(role -> status.equals(role.getStatus())).collect(Collectors.toList());
        }
        if (startTime != null && !startTime.isEmpty() && endTime != null && !endTime.isEmpty()) {
            LocalDateTime start = LocalDateTime.parse(startTime + "T00:00:00");
            LocalDateTime end = LocalDateTime.parse(endTime + "T23:59:59");
            roles = roles.stream()
                    .filter(role -> role.getCreatedAt() != null
                            && !role.getCreatedAt().isBefore(start) && !role.getCreatedAt().isAfter(end))
                    .collect(Collectors.toList());
        }
        Map<String, Object> response = success(roles);
        response.put("total", roles.size());
        return response;
    }

    @PreAuthorize("hasAuthority('API_ROLE_LIST')")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        Role role = roleService.findById(id);
        if (role == null) {
            return error(404, "角色不存在");
        }
        return success(role);
    }

    @AuditLog(module = "角色管理", operation = "新增角色")
    @PreAuthorize("hasAuthority('API_ROLE_ADD')")
    @PostMapping
    public Map<String, Object> create(@RequestBody Role role) {
        Map<String, Object> response = success(roleService.create(role));
        response.put("message", "创建成功");
        return response;
    }

    @AuditLog(module = "角色管理", operation = "编辑角色", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_EDIT')")
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody Role role) {
        Role saved = new Role();
        saved.setRoleCode(role.getRoleCode());
        saved.setRoleName(role.getRoleName());
        saved.setDescription(role.getDescription());
        saved.setRoleType(role.getRoleType());
        saved.setSort(role.getSort());
        saved.setStatus(role.getStatus());
        Map<String, Object> response = success(roleService.update(id, saved));
        permissionCacheService.invalidateRole(id);
        response.put("message", "更新成功");
        return response;
    }

    @AuditLog(module = "角色管理", operation = "删除角色", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_DELETE')")
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        permissionCacheService.invalidateRole(id);
        roleService.delete(id);
        return message("删除成功");
    }

    @AuditLog(module = "角色管理", operation = "启用/停用角色", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_EDIT')")
    @PutMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestBody StatusDTO dto) {
        roleService.changeStatus(id, dto.getStatus());
        permissionCacheService.invalidateRole(id);
        return message("状态更新成功");
    }

    /** 查询角色已配置的权限ID */
    @PreAuthorize("hasAuthority('API_ROLE_LIST')")
    @GetMapping("/{id}/permissions")
    public Map<String, Object> permissions(@PathVariable Long id) {
        if (roleService.findById(id) == null) {
            return error(404, "角色不存在");
        }
        return success(rolePermissionService.getPermissionIds(id));
    }

    /** 配置角色权限（全量替换） */
    @AuditLog(module = "角色管理", operation = "配置角色权限", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_EDIT')")
    @PutMapping("/{id}/permissions")
    public Map<String, Object> assignPermissions(@PathVariable Long id, @RequestBody RolePermissionDTO dto) {
        java.util.List<Long> before = rolePermissionService.getPermissionIds(id);
        rolePermissionService.assign(id, dto.getPermissionIds());
        permissionCacheService.invalidateRole(id);
        permissionAuditService.record("配置角色权限", String.valueOf(id), before, dto.getPermissionIds());
        return message("权限配置成功");
    }

    /** 权限批量配置（第五阶段）：一次为多个角色配置权限 */
    @AuditLog(module = "角色管理", operation = "批量配置权限")
    @PreAuthorize("hasAuthority('API_ROLE_EDIT')")
    @PutMapping("/batch/permissions")
    public Map<String, Object> batchAssignPermissions(@RequestBody BatchRolePermissionDTO dto) {
        java.util.Map<String, Object> before = new java.util.HashMap<>();
        if (dto.getRoleIds() != null) {
            for (Long roleId : dto.getRoleIds()) {
                if (roleId != null) {
                    before.put(String.valueOf(roleId), rolePermissionService.getPermissionIds(roleId));
                }
            }
        }
        java.util.List<Long> changed = systemBatchService.batchAssignPermissions(dto);
        for (Long roleId : changed) {
            permissionCacheService.invalidateRole(roleId);
        }
        permissionAuditService.record("批量配置权限", String.valueOf(changed), before, dto);
        Map<String, Object> response = message("批量权限配置成功");
        response.put("changedRoles", changed);
        return response;
    }

    /** 角色复制（第五阶段）：连同功能权限与数据范围一并复制 */
    @AuditLog(module = "角色管理", operation = "复制角色", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_ADD')")
    @PostMapping("/{id}/copy")
    public Map<String, Object> copyRole(@PathVariable Long id, @RequestBody RoleCopyDTO dto) {
        Long newRoleId = systemBatchService.copyRole(id, dto);
        Map<String, Object> response = success(roleService.findById(newRoleId));
        response.put("message", "角色复制成功");
        return response;
    }

    /** 查询角色数据权限 */
    @PreAuthorize("hasAuthority('API_ROLE_LIST')")
    @GetMapping("/{id}/data-scope")
    public Map<String, Object> dataScope(@PathVariable Long id) {
        if (roleService.findById(id) == null) {
            return error(404, "角色不存在");
        }
        return success(roleDataScopeService.get(id));
    }

    /** 配置角色数据权限（全量替换） */
    @AuditLog(module = "角色管理", operation = "配置数据权限", targetParam = "id")
    @PreAuthorize("hasAuthority('API_ROLE_EDIT')")
    @PutMapping("/{id}/data-scope")
    public Map<String, Object> assignDataScope(@PathVariable Long id, @RequestBody RoleDataScopeDTO dto) {
        com.orange.server.dto.RoleDataScopeVO before = roleDataScopeService.get(id);
        roleDataScopeService.save(id, dto);
        permissionCacheService.invalidateRole(id);
        permissionAuditService.record("配置数据权限", String.valueOf(id), before, dto);
        return message("数据权限配置成功");
    }

    /** 查询角色下的用户 */
    @PreAuthorize("hasAuthority('API_ROLE_LIST')")
    @GetMapping("/{id}/users")
    public Map<String, Object> users(@PathVariable Long id) {
        if (roleService.findById(id) == null) {
            return error(404, "角色不存在");
        }
        return success(permissionGrantMapper.findUsersByRoleId(id));
    }

    private Map<String, Object> success(Object data) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 200);
        response.put("data", data);
        return response;
    }

    private Map<String, Object> message(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 200);
        response.put("message", message);
        return response;
    }

    private Map<String, Object> error(int code, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", code);
        response.put("message", message);
        return response;
    }
}
