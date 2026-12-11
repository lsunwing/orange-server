package com.orange.server.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.entity.RoleDataScope;
import com.orange.server.mapper.RoleDataScopeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 预置角色默认数据范围（幂等）
 * 管理员=全部；普通用户=本部门及下级；审核员=本部门；访客=本人。
 * 已有配置不覆盖，界面修改后重启仍然保留。
 */
@Component
public class DataScopeSeeder {

    @Autowired
    private RoleDataScopeMapper roleDataScopeMapper;

    public void seed(Map<String, Long> roleIds) {
        ensure(roleIds.get("ADMIN"), 1, "系统管理员：全部数据");
        ensure(roleIds.get("USER"), 2, "普通用户：本部门及下级");
        ensure(roleIds.get("AUDITOR"), 3, "审核员：本部门");
        ensure(roleIds.get("GUEST"), 4, "访客：仅本人数据");
    }

    private void ensure(Long roleId, Integer scopeType, String description) {
        if (roleId == null) {
            return;
        }
        Long count = roleDataScopeMapper.selectCount(
                new LambdaQueryWrapper<RoleDataScope>().eq(RoleDataScope::getRoleId, roleId));
        if (count != null && count > 0) {
            return;
        }
        RoleDataScope scope = new RoleDataScope();
        scope.setRoleId(roleId);
        scope.setScopeType(scopeType);
        scope.setDescription(description);
        LocalDateTime now = LocalDateTime.now();
        scope.setCreatedAt(now);
        scope.setUpdatedAt(now);
        roleDataScopeMapper.insert(scope);
    }
}
