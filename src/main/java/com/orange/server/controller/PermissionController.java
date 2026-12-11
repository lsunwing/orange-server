package com.orange.server.controller;

import com.orange.server.audit.AuditLog;
import com.orange.server.dto.PermissionFormDTO;
import com.orange.server.dto.StatusDTO;
import com.orange.server.entity.Permission;
import com.orange.server.service.PermissionCacheService;
import com.orange.server.service.PermissionService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 权限管理接口（设计文档 4.5）
 */
@RestController
@RequestMapping("/api/permissions")
@CrossOrigin
public class PermissionController {

    @Autowired
    private PermissionService permissionService;

    @Autowired
    private PermissionCacheService permissionCacheService;

    @PreAuthorize("hasAuthority('API_PERMISSION_LIST')")
    @GetMapping
    public Map<String, Object> list() {
        Map<String, Object> response = success(permissionService.findAll());
        response.put("total", permissionService.findAll().size());
        return response;
    }

    @PreAuthorize("hasAuthority('API_PERMISSION_LIST')")
    @GetMapping("/tree")
    public Map<String, Object> tree() {
        return success(permissionService.tree());
    }

    @PreAuthorize("hasAuthority('API_PERMISSION_LIST')")
    @GetMapping("/menus")
    public Map<String, Object> menus() {
        return success(permissionService.findByType(2));
    }

    @PreAuthorize("hasAuthority('API_PERMISSION_LIST')")
    @GetMapping("/apis")
    public Map<String, Object> apis() {
        return success(permissionService.findByType(4));
    }

    @PreAuthorize("hasAuthority('API_PERMISSION_LIST')")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        Permission permission = permissionService.findById(id);
        if (permission == null) {
            return error(404, "权限不存在");
        }
        return success(permission);
    }

    @AuditLog(module = "权限管理", operation = "新增权限")
    @PreAuthorize("hasAuthority('API_PERMISSION_ADD')")
    @PostMapping
    public Map<String, Object> create(@RequestBody PermissionFormDTO form) {
        Map<String, Object> response = success(permissionService.create(form));
        permissionCacheService.invalidateAllUsers();
        response.put("message", "创建成功");
        return response;
    }

    @AuditLog(module = "权限管理", operation = "编辑权限", targetParam = "id")
    @PreAuthorize("hasAuthority('API_PERMISSION_EDIT')")
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody PermissionFormDTO form) {
        Map<String, Object> response = success(permissionService.update(id, form));
        permissionCacheService.invalidateAllUsers();
        response.put("message", "更新成功");
        return response;
    }

    @AuditLog(module = "权限管理", operation = "启用/停用权限", targetParam = "id")
    @PreAuthorize("hasAuthority('API_PERMISSION_EDIT')")
    @PutMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestBody StatusDTO dto) {
        permissionService.changeStatus(id, dto.getStatus());
        permissionCacheService.invalidateAllUsers();
        return message("状态更新成功");
    }

    @AuditLog(module = "权限管理", operation = "删除权限", targetParam = "id")
    @PreAuthorize("hasAuthority('API_PERMISSION_DELETE')")
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        permissionService.delete(id);
        permissionCacheService.invalidateAllUsers();
        return message("删除成功");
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
