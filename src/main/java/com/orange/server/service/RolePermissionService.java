package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.entity.Permission;
import com.orange.server.entity.Role;
import com.orange.server.entity.RolePermission;
import com.orange.server.mapper.PermissionMapper;
import com.orange.server.mapper.RoleMapper;
import com.orange.server.mapper.RolePermissionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class RolePermissionService {

    @Autowired
    private RolePermissionMapper rolePermissionMapper;

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private PermissionMapper permissionMapper;

    public List<Long> getPermissionIds(Long roleId) {
        List<RolePermission> relations = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        List<Long> ids = new ArrayList<>();
        for (RolePermission relation : relations) {
            ids.add(relation.getPermissionId());
        }
        return ids;
    }

    @Transactional(rollbackFor = Exception.class)
    public void assign(Long roleId, List<Long> permissionIds) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        Set<Long> distinct = new LinkedHashSet<>();
        if (permissionIds != null) {
            for (Long id : permissionIds) {
                if (id != null) {
                    distinct.add(id);
                }
            }
        }
        for (Long id : distinct) {
            Permission permission = permissionMapper.selectById(id);
            if (permission == null) {
                throw new BusinessException("权限不存在：" + id);
            }
            if (permission.getStatus() == null || permission.getStatus() != 1) {
                throw new BusinessException("权限已停用：" + permission.getPermissionName());
            }
        }

        rolePermissionMapper.delete(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        LocalDateTime now = LocalDateTime.now();
        for (Long id : distinct) {
            RolePermission relation = new RolePermission();
            relation.setRoleId(roleId);
            relation.setPermissionId(id);
            relation.setCreatedAt(now);
            rolePermissionMapper.insert(relation);
        }
    }
}
