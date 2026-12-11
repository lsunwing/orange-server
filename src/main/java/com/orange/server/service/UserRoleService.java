package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.UserRoleAssignmentDTO;
import com.orange.server.dto.UserRoleVO;
import com.orange.server.entity.Role;
import com.orange.server.entity.User;
import com.orange.server.entity.UserDept;
import com.orange.server.entity.UserRole;
import com.orange.server.mapper.PermissionGrantMapper;
import com.orange.server.mapper.RoleMapper;
import com.orange.server.mapper.UserDeptMapper;
import com.orange.server.mapper.UserMapper;
import com.orange.server.mapper.UserRoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserRoleService {

    @Autowired
    private UserRoleMapper userRoleMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private UserDeptMapper userDeptMapper;

    @Autowired
    private PermissionGrantMapper permissionGrantMapper;

    public List<UserRoleVO> getGrants(Long userId) {
        return permissionGrantMapper.findUserRoleGrants(userId);
    }

    /**
     * 全量替换用户角色授权。dept_id 是授权上下文而非部门归属，
     * 因此必须校验该部门确实属于用户（设计文档 3.5）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long userId, List<UserRoleAssignmentDTO> assignments) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        Set<Long> userDeptIds = new HashSet<>();
        for (UserDept relation : userDeptMapper.selectList(
                new LambdaQueryWrapper<UserDept>().eq(UserDept::getUserId, userId))) {
            userDeptIds.add(relation.getDeptId());
        }

        Set<String> seen = new HashSet<>();
        List<UserRole> grants = new ArrayList<>();
        if (assignments != null) {
            for (UserRoleAssignmentDTO item : assignments) {
                if (item == null || item.getRoleId() == null) {
                    continue;
                }
                Role role = roleMapper.selectById(item.getRoleId());
                if (role == null) {
                    throw new BusinessException("角色不存在：" + item.getRoleId());
                }
                if (role.getStatus() == null || role.getStatus() != 1) {
                    throw new BusinessException("角色已停用：" + role.getRoleName());
                }
                Long deptId = item.getDeptId();
                if (deptId != null && !userDeptIds.contains(deptId)) {
                    throw new BusinessException("用户不属于部门 " + deptId + "，不能在该部门授予角色");
                }
                String key = item.getRoleId() + ":" + (deptId == null ? 0 : deptId);
                if (!seen.add(key)) {
                    continue;
                }
                UserRole grant = new UserRole();
                grant.setUserId(userId);
                grant.setRoleId(item.getRoleId());
                grant.setDeptId(deptId);
                grant.setCreatedAt(LocalDateTime.now());
                grants.add(grant);
            }
        }

        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, userId));
        for (UserRole grant : grants) {
            userRoleMapper.insert(grant);
        }
    }
}
