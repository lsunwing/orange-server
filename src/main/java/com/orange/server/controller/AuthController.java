package com.orange.server.controller;

import com.orange.server.audit.LoginLogService;
import com.orange.server.dto.PermissionTreeNode;
import com.orange.server.dto.UserPermissionContext;
import com.orange.server.entity.Department;
import com.orange.server.entity.Permission;
import com.orange.server.entity.User;
import com.orange.server.entity.UserDept;
import com.orange.server.mapper.RelationCheckMapper;
import com.orange.server.mapper.UserMapper;
import com.orange.server.security.LoginSession;
import com.orange.server.security.SessionService;
import com.orange.server.service.DepartmentService;
import com.orange.server.service.PermissionCalculationService;
import com.orange.server.service.PermissionService;
import com.orange.server.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 认证接口（第二阶段的 Token 仍为内存会话，第四阶段替换 JWT + Redis）
 */
@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RelationCheckMapper relationCheckMapper;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private PermissionCalculationService permissionCalculationService;

    @Autowired
    private PermissionService permissionService;

    @Autowired
    private LoginLogService loginLogService;

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> loginRequest,
                                     HttpServletRequest request) {
        String username = loginRequest.get("username");
        String password = loginRequest.get("password");
        String device = request == null ? null : request.getHeader("User-Agent");
        String ip = clientIp(request);
        if (username == null || username.trim().isEmpty() || password == null) {
            loginLogService.record(null, username, 1, false, "用户名或密码为空", request);
            return error(400, "用户名和密码不能为空");
        }

        User user = userService.findByUsername(username.trim());
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            loginLogService.record(user == null ? null : user.getId(), username.trim(), 1, false, "用户名或密码错误", request);
            return error(401, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            loginLogService.record(user.getId(), username.trim(), 1, false, "用户已被禁用或锁定", request);
            return error(403, "用户已被禁用或锁定");
        }

        LoginSession session = sessionService.create(user.getId(), user.getPrimaryDeptId(), device, ip);
        userMapper.updateLastLoginTime(user.getId(), LocalDateTime.now());
        loginLogService.record(user.getId(), username.trim(), 1, true, null, request);

        Map<String, Object> data = buildUserInfo(user, session.getActiveDeptId());
        data.put("token", session.getToken());
        data.putAll(buildPermissionPayload(user.getId(), session.getActiveDeptId()));
        Map<String, Object> response = success(data);
        response.put("message", "登录成功");
        return response;
    }

    /** 刷新令牌：校验会话有效后签发新 token（设计文档 4.1） */
    @PostMapping("/refresh")
    public Map<String, Object> refresh(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = SessionService.extractToken(authorization);
        LoginSession session = sessionService.refresh(token);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("token", session.getToken());
        return success(data);
    }

    private String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip != null && ip.contains(",") ? ip.split(",")[0].trim() : ip;
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        sessionService.remove(SessionService.extractToken(authorization));
        return message("退出成功");
    }

    @GetMapping("/info")
    public Map<String, Object> info(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        LoginSession session = currentSession(authorization);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        User user = userService.findById(session.getUserId());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            sessionService.remove(session.getToken());
            return error(401, "登录已失效，请重新登录");
        }
        return success(buildUserInfo(user, session.getActiveDeptId()));
    }

    /** 当前用户上下文：基本信息 + 角色 + 权限编码 */
    @GetMapping("/me")
    public Map<String, Object> me(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        LoginSession session = currentSession(authorization);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        User user = userService.findById(session.getUserId());
        if (user == null) {
            return error(401, "登录已失效，请重新登录");
        }
        Map<String, Object> data = buildUserInfo(user, session.getActiveDeptId());
        data.putAll(buildPermissionPayload(user.getId(), session.getActiveDeptId()));
        return success(data);
    }

    /** 当前用户权限：菜单 + 按钮 + 接口编码，供前端动态菜单与权限指令使用 */
    @GetMapping("/permissions")
    public Map<String, Object> permissions(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        LoginSession session = currentSession(authorization);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        return success(buildPermissionPayload(session.getUserId(), session.getActiveDeptId()));
    }

    /** 当前用户所属部门 */
    @GetMapping("/departments")
    public Map<String, Object> departments(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        LoginSession session = currentSession(authorization);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        return success(departmentItems(session.getUserId(), session.getActiveDeptId()));
    }

    /** 切换当前工作部门：服务端强制校验归属，并重新计算有效角色与权限 */
    @PostMapping("/active-department")
    public Map<String, Object> switchDepartment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Long> body) {
        LoginSession session = currentSession(authorization);
        if (session == null) {
            return error(401, "登录已失效，请重新登录");
        }
        Long deptId = body.get("deptId");
        if (deptId == null) {
            return error(400, "部门ID不能为空");
        }
        Set<Long> owned = new HashSet<>();
        for (UserDept relation : userService.getRelations(session.getUserId())) {
            owned.add(relation.getDeptId());
        }
        if (!owned.contains(deptId)) {
            return error(403, "无权切换到该部门");
        }
        sessionService.setActiveDept(session.getToken(), deptId);
        Map<String, Object> data = new HashMap<>();
        data.put("activeDeptId", deptId);
        data.putAll(buildPermissionPayload(session.getUserId(), deptId));
        return success(data);
    }

    private LoginSession currentSession(String authorization) {
        LoginSession session = sessionService.get(SessionService.extractToken(authorization));
        if (session == null) {
            return null;
        }
        User user = userService.findById(session.getUserId());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            sessionService.remove(session.getToken());
            return null;
        }
        return session;
    }

    private Map<String, Object> buildPermissionPayload(Long userId, Long activeDeptId) {
        UserPermissionContext context = permissionCalculationService.calculate(userId, activeDeptId);
        Map<String, Object> payload = new HashMap<>();
        payload.put("roles", context.getRoleCodes());
        payload.put("permissions", context.getPermissions());
        payload.put("buttons", context.getButtons());
        payload.put("apiPermissions", context.getApis());

        List<Map<String, Object>> menus = new ArrayList<>();
        for (Permission permission : permissionService.findByCodes(context.getMenus())) {
            Map<String, Object> menu = new HashMap<>();
            menu.put("code", permission.getPermissionCode());
            menu.put("name", permission.getPermissionName());
            menu.put("path", permission.getRoutePath());
            menu.put("component", permission.getComponent());
            menu.put("icon", permission.getIcon());
            menu.put("sort", permission.getSort());
            menus.add(menu);
        }
        payload.put("menus", menus);
        return payload;
    }

    private Map<String, Object> buildUserInfo(User user, Long activeDeptId) {
        Map<String, Object> data = new HashMap<>();
        data.put("userId", user.getId());
        data.put("username", user.getUsername());
        data.put("realName", user.getRealName());
        data.put("avatar", user.getAvatar());
        data.put("activeDeptId", activeDeptId);
        data.put("roles", relationCheckMapper.findRoleCodesByUserId(user.getId()));
        data.put("departments", departmentItems(user.getId(), activeDeptId));
        return data;
    }

    private List<Map<String, Object>> departmentItems(Long userId, Long activeDeptId) {
        List<Map<String, Object>> departments = new ArrayList<>();
        for (UserDept relation : userService.getRelations(userId)) {
            Department dept = departmentService.findById(relation.getDeptId());
            if (dept == null) {
                continue;
            }
            Map<String, Object> item = new HashMap<>();
            item.put("deptId", dept.getId());
            item.put("deptName", dept.getDeptName());
            item.put("primary", Integer.valueOf(1).equals(relation.getIsPrimary()));
            item.put("active", dept.getId().equals(activeDeptId));
            departments.add(item);
        }
        return departments;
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
