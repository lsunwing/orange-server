package com.orange.server.security;

import lombok.Data;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户上下文：身份 + 当前工作部门。
 * 数据权限、业务创建人字段统一从这里取，不让每个 Controller 自己解析 Token。
 * 第四阶段切换 JWT 后只需替换填充来源，业务代码不变。
 */
@Data
public class CurrentUser {

    private Long userId;

    private String username;

    private Long activeDeptId;

    public static CurrentUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = auth.getPrincipal();
        return principal instanceof CurrentUser ? (CurrentUser) principal : null;
    }
}
