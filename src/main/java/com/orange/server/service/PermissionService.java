package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.PermissionFormDTO;
import com.orange.server.dto.PermissionTreeNode;
import com.orange.server.entity.Permission;
import com.orange.server.mapper.PermissionMapper;
import com.orange.server.mapper.RelationCheckMapper;
import com.orange.server.mapper.RolePermissionMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PermissionService {

    @Autowired
    private PermissionMapper permissionMapper;

    @Autowired
    private RolePermissionMapper rolePermissionMapper;

    public List<Permission> findAll() {
        List<Permission> list = permissionMapper.selectList(null);
        list.sort(Comparator.comparing(Permission::getParentId, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Permission::getPermissionType, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Permission::getSort, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Permission::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
        return list;
    }

    public List<Permission> findByType(Integer type) {
        List<Permission> list = permissionMapper.selectList(
                new LambdaQueryWrapper<Permission>().eq(Permission::getPermissionType, type));
        list.sort(Comparator.comparing(Permission::getSort, Comparator.nullsFirst(Comparator.naturalOrder())));
        return list;
    }

    /** 按权限编码集合查询菜单/按钮详情 */
    public List<Permission> findByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return new ArrayList<>();
        }
        return permissionMapper.selectList(
                new LambdaQueryWrapper<Permission>().in(Permission::getPermissionCode, codes));
    }

    public Permission findById(Long id) {
        return permissionMapper.selectById(id);
    }

    public List<PermissionTreeNode> tree() {
        List<Permission> all = findAll();
        Map<Long, PermissionTreeNode> nodeMap = new LinkedHashMap<>();
        for (Permission permission : all) {
            PermissionTreeNode node = new PermissionTreeNode();
            BeanUtils.copyProperties(permission, node);
            nodeMap.put(permission.getId(), node);
        }
        List<PermissionTreeNode> roots = new ArrayList<>();
        for (Permission permission : all) {
            PermissionTreeNode node = nodeMap.get(permission.getId());
            PermissionTreeNode parent = permission.getParentId() == null
                    ? null : nodeMap.get(permission.getParentId());
            if (parent != null && !parent.getId().equals(node.getId())) {
                parent.getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    @Transactional(rollbackFor = Exception.class)
    public Permission create(PermissionFormDTO form) {
        validate(form);
        if (countByCode(form.getPermissionCode(), null) > 0) {
            throw new BusinessException("权限编码已存在");
        }
        Permission permission = new Permission();
        copyForm(permission, form);
        LocalDateTime now = LocalDateTime.now();
        permission.setCreatedAt(now);
        permission.setUpdatedAt(now);
        permission.setDeleted(0);
        permissionMapper.insert(permission);
        return permission;
    }

    @Transactional(rollbackFor = Exception.class)
    public Permission update(Long id, PermissionFormDTO form) {
        Permission permission = findById(id);
        if (permission == null) {
            throw new BusinessException("权限不存在");
        }
        if (form.getPermissionCode() != null && !form.getPermissionCode().trim().isEmpty()
                && countByCode(form.getPermissionCode().trim(), id) > 0) {
            throw new BusinessException("权限编码已存在");
        }
        validate(form);
        copyForm(permission, form);
        permission.setUpdatedAt(LocalDateTime.now());
        permissionMapper.updateById(permission);
        return permission;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (findById(id) == null) {
            throw new BusinessException("权限不存在");
        }
        long children = permissionMapper.selectCount(
                new LambdaQueryWrapper<Permission>().eq(Permission::getParentId, id));
        if (children > 0) {
            throw new BusinessException("存在下级权限，禁止删除");
        }
        long grants = rolePermissionMapper.selectCount(
                new LambdaQueryWrapper<com.orange.server.entity.RolePermission>()
                        .eq(com.orange.server.entity.RolePermission::getPermissionId, id));
        if (grants > 0) {
            throw new BusinessException("权限已分配给角色，禁止删除");
        }
        permissionMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        Permission permission = findById(id);
        if (permission == null) {
            throw new BusinessException("权限不存在");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("权限状态只能是 1正常 / 0停用");
        }
        permission.setStatus(status);
        permission.setUpdatedAt(LocalDateTime.now());
        permissionMapper.updateById(permission);
    }

    private void validate(PermissionFormDTO form) {
        if (form.getPermissionCode() == null || form.getPermissionCode().trim().isEmpty()) {
            throw new BusinessException("权限编码不能为空");
        }
        if (form.getPermissionName() == null || form.getPermissionName().trim().isEmpty()) {
            throw new BusinessException("权限名称不能为空");
        }
        if (form.getPermissionType() == null || form.getPermissionType() < 1 || form.getPermissionType() > 4) {
            throw new BusinessException("权限类型只能是 1目录 / 2菜单 / 3按钮 / 4接口");
        }
    }

    private void copyForm(Permission target, PermissionFormDTO form) {
        if (form.getPermissionCode() != null && !form.getPermissionCode().trim().isEmpty()) {
            target.setPermissionCode(form.getPermissionCode().trim());
        }
        if (form.getPermissionName() != null && !form.getPermissionName().trim().isEmpty()) {
            target.setPermissionName(form.getPermissionName().trim());
        }
        if (form.getPermissionType() != null) {
            target.setPermissionType(form.getPermissionType());
        }
        if (form.getParentId() != null) {
            target.setParentId(form.getParentId());
        } else if (target.getParentId() == null) {
            target.setParentId(0L);
        }
        if (form.getRoutePath() != null) target.setRoutePath(form.getRoutePath());
        if (form.getComponent() != null) target.setComponent(form.getComponent());
        if (form.getIcon() != null) target.setIcon(form.getIcon());
        if (form.getApiMethod() != null) target.setApiMethod(form.getApiMethod());
        if (form.getApiPath() != null) target.setApiPath(form.getApiPath());
        if (form.getResource() != null) target.setResource(form.getResource());
        if (form.getDescription() != null) target.setDescription(form.getDescription());
        if (form.getSort() != null) target.setSort(form.getSort());
        if (form.getStatus() != null) {
            if (form.getStatus() != 0 && form.getStatus() != 1) {
                throw new BusinessException("权限状态只能是 1正常 / 0停用");
            }
            target.setStatus(form.getStatus());
        }
    }

    private long countByCode(String code, Long excludeId) {
        LambdaQueryWrapper<Permission> wrapper = new LambdaQueryWrapper<Permission>()
                .eq(Permission::getPermissionCode, code);
        if (excludeId != null) {
            wrapper.ne(Permission::getId, excludeId);
        }
        return permissionMapper.selectCount(wrapper);
    }
}
