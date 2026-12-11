package com.orange.server.controller;

import com.orange.server.audit.AuditLog;
import com.orange.server.dto.DepartmentTreeNode;
import com.orange.server.dto.StatusDTO;
import com.orange.server.entity.Department;
import com.orange.server.service.DepartmentService;
import com.orange.server.service.PermissionCacheService;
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
 * 部门管理接口（设计文档 4.3）
 */
@RestController
@RequestMapping("/api/departments")
@CrossOrigin
public class DepartmentController {

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private PermissionCacheService permissionCacheService;

    @PreAuthorize("hasAuthority('API_DEPT_LIST')")
    @GetMapping
    public Map<String, Object> list() {
        return success(departmentService.findAll());
    }

    @PreAuthorize("hasAuthority('API_DEPT_LIST')")
    @GetMapping("/tree")
    public Map<String, Object> tree() {
        return success(departmentService.tree());
    }

    @PreAuthorize("hasAuthority('API_DEPT_LIST')")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        Department dept = departmentService.findById(id);
        if (dept == null) {
            return error(404, "部门不存在");
        }
        return success(dept);
    }

    @AuditLog(module = "部门管理", operation = "新增部门")
    @PreAuthorize("hasAuthority('API_DEPT_ADD')")
    @PostMapping
    public Map<String, Object> create(@RequestBody Department department) {
        Map<String, Object> response = success(departmentService.create(department));
        permissionCacheService.invalidateAllUsers();
        response.put("message", "创建成功");
        return response;
    }

    @AuditLog(module = "部门管理", operation = "编辑部门", targetParam = "id")
    @PreAuthorize("hasAuthority('API_DEPT_EDIT')")
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody Department department) {
        Map<String, Object> response = success(departmentService.update(id, department));
        permissionCacheService.invalidateAllUsers();
        response.put("message", "更新成功");
        return response;
    }

    @AuditLog(module = "部门管理", operation = "删除部门", targetParam = "id")
    @PreAuthorize("hasAuthority('API_DEPT_DELETE')")
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        departmentService.delete(id);
        permissionCacheService.invalidateAllUsers();
        return message("删除成功");
    }

    @AuditLog(module = "部门管理", operation = "启用/停用部门", targetParam = "id")
    @PreAuthorize("hasAuthority('API_DEPT_EDIT')")
    @PutMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestBody StatusDTO dto) {
        departmentService.changeStatus(id, dto.getStatus());
        permissionCacheService.invalidateAllUsers();
        return message("状态更新成功");
    }

    @PreAuthorize("hasAuthority('API_DEPT_LIST')")
    @GetMapping("/{id}/children")
    public Map<String, Object> children(@PathVariable Long id) {
        List<DepartmentTreeNode> children = departmentService.children(id);
        return success(children);
    }

    @PreAuthorize("hasAuthority('API_DEPT_LIST')")
    @GetMapping("/{id}/users")
    public Map<String, Object> users(@PathVariable Long id) {
        return success(departmentService.users(id));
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
