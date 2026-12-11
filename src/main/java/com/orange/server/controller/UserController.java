package com.orange.server.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.orange.server.audit.AuditLog;
import com.orange.server.dto.AssignDeptDTO;
import com.orange.server.dto.BatchDeptAdjustDTO;
import com.orange.server.dto.DataScopeResult;
import com.orange.server.dto.DepartmentTreeNode;
import com.orange.server.dto.ResetPasswordDTO;
import com.orange.server.dto.RolePermissionDTO;
import com.orange.server.dto.StatusDTO;
import com.orange.server.dto.UserFormDTO;
import com.orange.server.dto.UserImportResultDTO;
import com.orange.server.dto.UserRolesDTO;
import com.orange.server.dto.UserVO;
import com.orange.server.entity.User;
import com.orange.server.entity.UserDept;
import com.orange.server.security.CurrentUser;
import com.orange.server.security.SessionService;
import com.orange.server.service.DataScopeService;
import com.orange.server.service.DepartmentService;
import com.orange.server.service.PermissionAuditService;
import com.orange.server.service.PermissionCacheService;
import com.orange.server.service.SystemBatchService;
import com.orange.server.service.UserRoleService;
import com.orange.server.service.UserService;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户管理接口（设计文档 4.2）
 * 所有针对用户数据的方法都叠加数据权限，防止知道 ID 越权访问。
 */
@RestController
@RequestMapping("/api/users")
@CrossOrigin
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private DataScopeService dataScopeService;

    @Autowired
    private PermissionCacheService permissionCacheService;

    @Autowired
    private SystemBatchService systemBatchService;

    @Autowired
    private PermissionAuditService permissionAuditService;

    @PreAuthorize("hasAuthority('API_USER_LIST')")
    @GetMapping
    public Map<String, Object> list(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String realName,
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) String departmentName,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        DataScopeResult scope = dataScopeService.current();
        IPage<UserVO> page = userService.page(username, realName, roleName, departmentName,
                status, startTime, endTime, pageNum, pageSize, scope);
        Map<String, Object> response = success(page.getRecords());
        response.put("total", page.getTotal());
        response.put("pageNum", page.getCurrent());
        response.put("pageSize", page.getSize());
        return response;
    }

    /** 导出同样受数据权限约束（设计文档 6.3） */
    @PreAuthorize("hasAuthority('API_USER_LIST')")
    @GetMapping("/export")
    public void export(@RequestParam(required = false) String username,
                       @RequestParam(required = false) String realName,
                       @RequestParam(required = false) String roleName,
                       @RequestParam(required = false) String departmentName,
                       @RequestParam(required = false) Integer status,
                       @RequestParam(required = false) String startTime,
                       @RequestParam(required = false) String endTime,
                       HttpServletResponse response) throws IOException {
        List<UserVO> users = userService.export(username, realName, roleName, departmentName,
                status, startTime, endTime, dataScopeService.current());
        String fileName = "users_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=" + URLEncoder.encode(fileName, "UTF-8"));
        StringBuilder csv = new StringBuilder("\uFEFF账号,姓名,手机号,邮箱,部门,状态,创建时间\n");
        for (UserVO user : users) {
            csv.append(escape(user.getUsername())).append(',')
                    .append(escape(user.getRealName())).append(',')
                    .append(escape(user.getPhone())).append(',')
                    .append(escape(user.getEmail())).append(',')
                    .append(escape(user.getDeptNames())).append(',')
                    .append(statusText(user.getStatus())).append(',')
                    .append(escape(String.valueOf(user.getCreatedAt()))).append('\n');
        }
        response.getWriter().write(csv.toString());
    }

    @PreAuthorize("hasAuthority('API_USER_LIST')")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        return success(userService.detail(id, dataScopeService.current()));
    }

    @AuditLog(module = "用户管理", operation = "新增用户")
    @PreAuthorize("hasAuthority('API_USER_ADD')")
    @PostMapping
    public Map<String, Object> create(@RequestBody UserFormDTO dto) {
        Map<String, Object> response = success(userService.create(dto, dataScopeService.current()));
        response.put("message", "创建成功");
        return response;
    }

    @AuditLog(module = "用户管理", operation = "编辑用户", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody UserFormDTO dto) {
        Map<String, Object> response = success(userService.update(id, dto, dataScopeService.current()));
        permissionCacheService.invalidateUser(id);
        response.put("message", "更新成功");
        return response;
    }

    @AuditLog(module = "用户管理", operation = "删除用户", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_DELETE')")
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        userService.delete(id, dataScopeService.current());
        sessionService.removeByUser(id);
        permissionCacheService.invalidateUser(id);
        return message("删除成功");
    }

    @AuditLog(module = "用户管理", operation = "启用/禁用用户", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestBody StatusDTO dto) {
        userService.changeStatus(id, dto.getStatus(), dataScopeService.current());
        permissionCacheService.invalidateUser(id);
        if (dto.getStatus() != null && dto.getStatus() != 1) {
            sessionService.removeByUser(id);
        }
        return message("状态更新成功");
    }

    @AuditLog(module = "用户管理", operation = "重置密码", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/{id}/password")
    public Map<String, Object> resetPassword(@PathVariable Long id, @RequestBody ResetPasswordDTO dto) {
        userService.resetPassword(id, dto.getPassword(), dataScopeService.current());
        sessionService.removeByUser(id);
        permissionCacheService.invalidateUser(id);
        return message("密码重置成功");
    }

    @PreAuthorize("hasAuthority('API_USER_LIST')")
    @GetMapping("/{id}/departments")
    public Map<String, Object> departments(@PathVariable Long id) {
        userService.assertInScope(id, dataScopeService.current());
        List<UserDept> relations = userService.getRelations(id);
        return success(relations);
    }

    @AuditLog(module = "用户管理", operation = "分配部门", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/{id}/departments")
    public Map<String, Object> assignDepartments(@PathVariable Long id, @RequestBody AssignDeptDTO dto) {
        userService.assignDepartments(id, dto, dataScopeService.current());
        permissionCacheService.invalidateUser(id);
        return message("部门分配成功");
    }

    /** 查询用户角色授权（含部门维度） */
    @PreAuthorize("hasAuthority('API_USER_LIST')")
    @GetMapping("/{id}/roles")
    public Map<String, Object> roles(@PathVariable Long id) {
        userService.assertInScope(id, dataScopeService.current());
        return success(userRoleService.getGrants(id));
    }

    /** 分配用户角色（全量替换） */
    @AuditLog(module = "用户管理", operation = "分配角色", targetParam = "id")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/{id}/roles")
    public Map<String, Object> assignRoles(@PathVariable Long id, @RequestBody UserRolesDTO dto) {
        userService.assertInScope(id, dataScopeService.current());
        java.util.List<com.orange.server.dto.UserRoleVO> before = userRoleService.getGrants(id);
        userRoleService.assign(id, dto.getAssignments());
        permissionCacheService.invalidateUser(id);
        permissionAuditService.record("分配用户角色", String.valueOf(id), before, dto.getAssignments());
        return message("角色分配成功");
    }

    /** 用户导入模板（第五阶段）：返回 CSV 模板，可用 Excel 打开后另存为 xlsx */
    @PreAuthorize("hasAuthority('API_USER_ADD')")
    @GetMapping("/import-template")
    public void importTemplate(HttpServletResponse response) throws IOException {
        String fileName = "user_import_template.csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=" + URLEncoder.encode(fileName, "UTF-8"));
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("账号,姓名,密码,手机号,邮箱,部门编码,状态\n");
        csv.append("\"zhangsan1\",\"张三\",\"123456\",\"13800000009\",\"zhangsan@example.com\",\"DEV/OPS\",1\n");
        csv.append("\"lisi1\",\"李四\",\"\",\"\",\"\",\"FIN\",2\n");
        csv.append("说明：账号/姓名/部门编码必填；密码留空使用默认密码；部门编码多个用 / 分隔；状态1正常2禁用\n");
        response.getWriter().write(csv.toString());
    }

    /** 用户批量导入（第五阶段）：解析 Excel 逐行创建用户，单行失败不影响其余数据 */
    @AuditLog(module = "用户管理", operation = "批量导入用户")
    @PreAuthorize("hasAuthority('API_USER_ADD')")
    @PostMapping("/import")
    public Map<String, Object> importUsers(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String defaultPassword) {
        DataScopeResult scope = dataScopeService.current();
        UserImportResultDTO result = systemBatchService.importUsers(file, defaultPassword, scope);
        permissionAuditService.record("批量导入用户", String.valueOf(result.getTotal()), null, result);
        Map<String, Object> response = success(result);
        response.put("message", "导入完成：成功 " + result.getSuccess() + " 条，失败 " + result.getFail() + " 条");
        return response;
    }

    /** 部门批量调整（第五阶段）：批量修改多个用户所属部门，逐个校验数据权限 */
    @AuditLog(module = "用户管理", operation = "批量调整部门")
    @PreAuthorize("hasAuthority('API_USER_EDIT')")
    @PutMapping("/batch/departments")
    public Map<String, Object> batchAdjustDepartments(@RequestBody BatchDeptAdjustDTO dto) {
        java.util.Map<String, Object> before = new java.util.HashMap<>();
        if (dto.getUserIds() != null) {
            for (Long userId : dto.getUserIds()) {
                if (userId != null) {
                    before.put(String.valueOf(userId), userService.getDeptIds(userId));
                }
            }
        }
        java.util.List<Long> changed = systemBatchService.batchAdjustDepartments(dto, dataScopeService.current());
        for (Long userId : changed) {
            permissionCacheService.invalidateUser(userId);
        }
        permissionAuditService.record("批量调整部门", String.valueOf(changed), before, dto);
        Map<String, Object> response = message("批量调整部门成功");
        response.put("changedUsers", changed);
        return response;
    }

    /** 可选部门数据源：完整部门树 */
    @PreAuthorize("hasAuthority('API_USER_LIST') or hasAuthority('API_USER_EDIT') or hasAuthority('API_USER_ADD')")
    @GetMapping("/department-options")
    public Map<String, Object> departmentOptions() {
        return success(departmentService.tree());
    }

    private String statusText(Integer status) {
        if (status == null) return "";
        if (status == 1) return "正常";
        if (status == 2) return "禁用";
        if (status == 3) return "锁定";
        return String.valueOf(status);
    }

    private String escape(String value) {
        if (value == null) return "";
        String text = value.replace("\"", "\"\"");
        return "\"" + text + "\"";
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
}
