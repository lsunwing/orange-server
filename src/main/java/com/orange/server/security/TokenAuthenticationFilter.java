package com.orange.server.security;

import com.orange.server.dto.UserPermissionContext;
import com.orange.server.entity.User;
import com.orange.server.service.PermissionCacheService;
import com.orange.server.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JWT 认证过滤器：解析令牌 -> 校验 Redis 会话 -> 读取（缓存的）有效接口权限 -> 写入 SecurityContext。
 * 无 Token / 无效 Token 时保持匿名，不影响未加 @PreAuthorize 的接口（报表、任务等）。
 */
@Component
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private SessionService sessionService;

    @Autowired
    private PermissionCacheService permissionCacheService;

    @Autowired
    private UserService userService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = SessionService.extractToken(request.getHeader("Authorization"));
        LoginSession session = sessionService.get(token);
        if (session != null) {
            User user = userService.findById(session.getUserId());
            if (user != null && user.getStatus() != null && user.getStatus() == 1) {
                UserPermissionContext context = permissionCacheService.get(
                        session.getUserId(), session.getActiveDeptId());
                List<SimpleGrantedAuthority> authorities = context.getApis().stream()
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());
                CurrentUser currentUser = new CurrentUser();
                currentUser.setUserId(session.getUserId());
                currentUser.setUsername(user.getUsername());
                currentUser.setActiveDeptId(session.getActiveDeptId());
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(currentUser, token, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                sessionService.remove(token);
            }
        }
        chain.doFilter(request, response);
    }
}
