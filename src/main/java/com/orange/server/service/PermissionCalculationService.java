package com.orange.server.service;

import com.orange.server.dto.UserPermissionContext;
import com.orange.server.mapper.PermissionGrantMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 权限计算入口：全局角色 + 当前工作部门角色的权限并集
 */
@Service
public class PermissionCalculationService {

    @Autowired
    private PermissionGrantMapper permissionGrantMapper;

    public UserPermissionContext calculate(Long userId, Long activeDeptId) {
        UserPermissionContext context = new UserPermissionContext();
        context.setUserId(userId);
        context.setActiveDeptId(activeDeptId);
        context.setRoleCodes(permissionGrantMapper.findRoleCodes(userId, activeDeptId));
        context.setMenus(permissionGrantMapper.findPermissionCodes(userId, activeDeptId, 2));
        context.setButtons(permissionGrantMapper.findPermissionCodes(userId, activeDeptId, 3));
        context.setApis(permissionGrantMapper.findPermissionCodes(userId, activeDeptId, 4));

        List<String> all = new ArrayList<>();
        all.addAll(permissionGrantMapper.findPermissionCodes(userId, activeDeptId, 1));
        all.addAll(context.getMenus());
        all.addAll(context.getButtons());
        all.addAll(context.getApis());
        context.setPermissions(new ArrayList<>(new LinkedHashSet<>(all)));
        return context;
    }
}
