package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.RoleDataScopeDTO;
import com.orange.server.dto.RoleDataScopeVO;
import com.orange.server.entity.Department;
import com.orange.server.entity.Role;
import com.orange.server.entity.RoleDataScope;
import com.orange.server.entity.RoleDataScopeDept;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.RoleDataScopeDeptMapper;
import com.orange.server.mapper.RoleDataScopeMapper;
import com.orange.server.mapper.RoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色数据范围配置（设计文档 4.4 / 6.2）
 */
@Service
public class RoleDataScopeService {

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private RoleDataScopeMapper roleDataScopeMapper;

    @Autowired
    private RoleDataScopeDeptMapper roleDataScopeDeptMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Transactional(rollbackFor = Exception.class)
    public void save(Long roleId, RoleDataScopeDTO dto) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        Integer scopeType = dto.getScopeType();
        if (scopeType == null || scopeType < 1 || scopeType > 5) {
            throw new BusinessException("数据范围类型只能是 1全部 / 2本部门及下级 / 3本部门 / 4本人 / 5指定部门");
        }

        Set<Long> deptIds = new LinkedHashSet<>();
        if (scopeType == 5) {
            if (dto.getDeptIds() == null || dto.getDeptIds().isEmpty()) {
                throw new BusinessException("指定部门数据范围必须选择至少一个部门");
            }
            for (Long deptId : dto.getDeptIds()) {
                if (deptId == null) {
                    continue;
                }
                Department dept = departmentMapper.selectById(deptId);
                if (dept == null) {
                    throw new BusinessException("部门不存在：" + deptId);
                }
                deptIds.add(deptId);
            }
            if (deptIds.isEmpty()) {
                throw new BusinessException("请至少选择一个指定部门");
            }
        }

        RoleDataScope scope = roleDataScopeMapper.selectOne(
                new LambdaQueryWrapper<RoleDataScope>().eq(RoleDataScope::getRoleId, roleId));
        LocalDateTime now = LocalDateTime.now();
        if (scope == null) {
            scope = new RoleDataScope();
            scope.setRoleId(roleId);
            scope.setCreatedAt(now);
        }
        scope.setScopeType(scopeType);
        scope.setDescription(description(scopeType));
        scope.setUpdatedAt(now);
        if (scope.getId() == null) {
            roleDataScopeMapper.insert(scope);
        } else {
            roleDataScopeMapper.updateById(scope);
        }

        roleDataScopeDeptMapper.delete(
                new LambdaQueryWrapper<RoleDataScopeDept>().eq(RoleDataScopeDept::getRoleId, roleId));
        for (Long deptId : deptIds) {
            RoleDataScopeDept relation = new RoleDataScopeDept();
            relation.setRoleId(roleId);
            relation.setDeptId(deptId);
            relation.setCreatedAt(now);
            roleDataScopeDeptMapper.insert(relation);
        }
    }

    public RoleDataScopeVO get(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setRoleId(roleId);
        RoleDataScope scope = roleDataScopeMapper.selectOne(
                new LambdaQueryWrapper<RoleDataScope>().eq(RoleDataScope::getRoleId, roleId));
        if (scope == null) {
            // 未配置时默认拒绝：scopeType=0 表示未配置
            vo.setScopeType(0);
            return vo;
        }
        vo.setScopeType(scope.getScopeType());
        vo.setDescription(scope.getDescription());
        List<RoleDataScopeDept> depts = roleDataScopeDeptMapper.selectList(
                new LambdaQueryWrapper<RoleDataScopeDept>().eq(RoleDataScopeDept::getRoleId, roleId));
        for (RoleDataScopeDept dept : depts) {
            vo.getDeptIds().add(dept.getDeptId());
        }
        return vo;
    }

    /** 删除角色时清理其数据范围配置 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByRole(Long roleId) {
        roleDataScopeMapper.delete(new LambdaQueryWrapper<RoleDataScope>()
                .eq(RoleDataScope::getRoleId, roleId));
        roleDataScopeDeptMapper.delete(new LambdaQueryWrapper<RoleDataScopeDept>()
                .eq(RoleDataScopeDept::getRoleId, roleId));
    }

    private String description(Integer scopeType) {
        if (scopeType == null) return null;
        switch (scopeType) {
            case 1: return "全部数据";
            case 2: return "本部门及下级";
            case 3: return "本部门";
            case 4: return "本人数据";
            case 5: return "指定部门";
            default: return null;
        }
    }
}
