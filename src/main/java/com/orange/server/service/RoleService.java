package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.entity.Role;
import com.orange.server.mapper.RelationCheckMapper;
import com.orange.server.mapper.RoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class RoleService {

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private RelationCheckMapper relationCheckMapper;

    public List<Role> findAll() {
        List<Role> roles = roleMapper.selectList(null);
        roles.sort(Comparator.comparing(Role::getSort, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Role::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
        return roles;
    }

    public Role findById(Long id) {
        return roleMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public Role create(Role form) {
        if (form.getRoleCode() == null || form.getRoleCode().trim().isEmpty()) {
            throw new BusinessException("角色编码不能为空");
        }
        if (form.getRoleName() == null || form.getRoleName().trim().isEmpty()) {
            throw new BusinessException("角色名称不能为空");
        }
        if (countByCode(form.getRoleCode().trim(), null) > 0) {
            throw new BusinessException("角色编码已存在");
        }
        Role role = new Role();
        role.setRoleCode(form.getRoleCode().trim());
        role.setRoleName(form.getRoleName().trim());
        role.setDescription(form.getDescription());
        role.setRoleType(form.getRoleType() == null ? 2 : form.getRoleType());
        role.setStatus(form.getStatus() == null ? 1 : form.getStatus());
        role.setSort(form.getSort() == null ? 0 : form.getSort());
        validateStatus(role.getStatus());
        LocalDateTime now = LocalDateTime.now();
        role.setCreatedAt(now);
        role.setUpdatedAt(now);
        role.setDeleted(0);
        roleMapper.insert(role);
        return role;
    }

    @Transactional(rollbackFor = Exception.class)
    public Role update(Long id, Role form) {
        Role role = findById(id);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        if (form.getRoleCode() != null && !form.getRoleCode().trim().isEmpty()
                && countByCode(form.getRoleCode().trim(), id) > 0) {
            throw new BusinessException("角色编码已存在");
        }
        if (form.getRoleCode() != null && !form.getRoleCode().trim().isEmpty()) {
            role.setRoleCode(form.getRoleCode().trim());
        }
        if (form.getRoleName() != null && !form.getRoleName().trim().isEmpty()) {
            role.setRoleName(form.getRoleName().trim());
        }
        if (form.getDescription() != null) {
            role.setDescription(form.getDescription());
        }
        if (form.getRoleType() != null) {
            role.setRoleType(form.getRoleType());
        }
        if (form.getSort() != null) {
            role.setSort(form.getSort());
        }
        if (form.getStatus() != null) {
            validateStatus(form.getStatus());
            role.setStatus(form.getStatus());
        }
        role.setUpdatedAt(LocalDateTime.now());
        roleMapper.updateById(role);
        return role;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Role role = findById(id);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        if (relationCheckMapper.countRoleUsers(id) > 0) {
            throw new BusinessException("存在用户授权，禁止删除");
        }
        if (relationCheckMapper.countRolePermissions(id) > 0) {
            throw new BusinessException("角色已配置权限，禁止删除");
        }
        if (relationCheckMapper.countRoleScopes(id) > 0) {
            throw new BusinessException("角色已配置数据权限，禁止删除");
        }
        roleMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        Role role = findById(id);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        validateStatus(status);
        role.setStatus(status);
        role.setUpdatedAt(LocalDateTime.now());
        roleMapper.updateById(role);
    }

    private long countByCode(String code, Long excludeId) {
        LambdaQueryWrapper<Role> wrapper = new LambdaQueryWrapper<Role>().eq(Role::getRoleCode, code);
        if (excludeId != null) {
            wrapper.ne(Role::getId, excludeId);
        }
        return roleMapper.selectCount(wrapper);
    }

    private void validateStatus(Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("角色状态只能是 1正常 / 0停用");
        }
    }
}
