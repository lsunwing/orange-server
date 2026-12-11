package com.orange.server.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.AssignDeptDTO;
import com.orange.server.dto.DataScopeResult;
import com.orange.server.dto.UserFormDTO;
import com.orange.server.dto.UserVO;
import com.orange.server.entity.Department;
import com.orange.server.entity.User;
import com.orange.server.entity.UserDept;
import com.orange.server.entity.UserRole;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.UserDeptMapper;
import com.orange.server.mapper.UserMapper;
import com.orange.server.mapper.UserRoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;

@Service
public class UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UserDeptMapper userDeptMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private UserRoleMapper userRoleMapper;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private DataScopeService dataScopeService;

    public IPage<UserVO> page(String username, String realName, String roleName, String deptName,
                              Integer status, String startTime, String endTime,
                              Integer pageNum, Integer pageSize, DataScopeResult scope) {
        int current = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
        return userMapper.selectUserPage(new Page<>(current, size),
                blankToNull(username), blankToNull(realName), blankToNull(roleName),
                blankToNull(deptName), status, blankToNull(startTime), blankToNull(endTime), scope);
    }

    /** 数据范围内的全部用户（导出使用） */
    public List<UserVO> export(String username, String realName, String roleName, String deptName,
                               Integer status, String startTime, String endTime, DataScopeResult scope) {
        return userMapper.selectUsersForExport(
                blankToNull(username), blankToNull(realName), blankToNull(roleName),
                blankToNull(deptName), status, blankToNull(startTime), blankToNull(endTime), scope);
    }

    public User findById(Long id) {
        return userMapper.selectById(id);
    }

    public User findByUsername(String username) {
        return userMapper.findByUsername(username);
    }

    /** 用户详情：基本信息 + 所属部门ID，供编辑页面回显 */
    public Map<String, Object> detail(Long id, DataScopeResult scope) {
        User user = findById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        Map<String, Object> result = new HashMap<>();
        result.put("user", user);
        result.put("deptIds", getDeptIds(id));
        return result;
    }

    /** 用户的部门关联明细（含是否主部门） */
    public List<UserDept> getRelations(Long userId) {
        return userDeptMapper.selectList(
                new LambdaQueryWrapper<UserDept>().eq(UserDept::getUserId, userId));
    }

    public List<Long> getDeptIds(Long userId) {
        return getRelations(userId).stream().map(UserDept::getDeptId).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public User create(UserFormDTO dto, DataScopeResult scope) {
        String username = dto.getUsername() == null ? "" : dto.getUsername().trim();
        if (username.isEmpty()) {
            throw new BusinessException("登录账号不能为空");
        }
        if (dto.getRealName() == null || dto.getRealName().trim().isEmpty()) {
            throw new BusinessException("真实姓名不能为空");
        }
        if (dto.getPassword() == null || dto.getPassword().trim().isEmpty()) {
            throw new BusinessException("初始密码不能为空");
        }
        if (userMapper.findByUsername(username) != null) {
            throw new BusinessException("登录账号已存在");
        }
        assertCanWriteDepts(dto.getDeptIds(), scope);

        User user = new User();
        user.setUsername(username);
        user.setRealName(dto.getRealName().trim());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setAvatar(dto.getAvatar());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        validateStatus(user.getStatus());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setDeleted(0);
        userMapper.insert(user);

        syncDepartments(user.getId(), dto.getPrimaryDeptId(), dto.getDeptIds());
        return userMapper.selectById(user.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public User update(Long id, UserFormDTO dto, DataScopeResult scope) {
        User user = findById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        if (dto.getDeptIds() != null) {
            assertCanWriteDepts(dto.getDeptIds(), scope);
        }
        if (dto.getUsername() != null && !dto.getUsername().trim().isEmpty()) {
            String username = dto.getUsername().trim();
            User exists = userMapper.findByUsername(username);
            if (exists != null && !exists.getId().equals(id)) {
                throw new BusinessException("登录账号已存在");
            }
            user.setUsername(username);
        }
        if (dto.getRealName() != null && !dto.getRealName().trim().isEmpty()) {
            user.setRealName(dto.getRealName().trim());
        }
        if (dto.getPhone() != null) {
            user.setPhone(dto.getPhone());
        }
        if (dto.getEmail() != null) {
            user.setEmail(dto.getEmail());
        }
        if (dto.getAvatar() != null) {
            user.setAvatar(dto.getAvatar());
        }
        if (dto.getStatus() != null) {
            validateStatus(dto.getStatus());
            user.setStatus(dto.getStatus());
        }
        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);

        if (dto.getDeptIds() != null) {
            syncDepartments(id, dto.getPrimaryDeptId(), dto.getDeptIds());
        }
        return userMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, DataScopeResult scope) {
        if (findById(id) == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        userMapper.deleteById(id);
        userDeptMapper.delete(new LambdaQueryWrapper<UserDept>().eq(UserDept::getUserId, id));
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, id));
    }

    public void changeStatus(Long id, Integer status, DataScopeResult scope) {
        User user = findById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        validateStatus(status);
        user.setStatus(status);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void resetPassword(Long id, String password, DataScopeResult scope) {
        User user = findById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        if (password == null || password.trim().length() < 6) {
            throw new BusinessException("密码长度不能少于 6 位");
        }
        user.setPassword(passwordEncoder.encode(password));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public void assignDepartments(Long id, AssignDeptDTO dto, DataScopeResult scope) {
        if (findById(id) == null) {
            throw new BusinessException("用户不存在");
        }
        assertInScope(id, scope);
        assertCanWriteDepts(dto.getDeptIds(), scope);
        syncDepartments(id, dto.getPrimaryDeptId(), dto.getDeptIds());
    }

    /** 目标用户是否在当前数据范围内，否则拒绝（403） */
    public void assertInScope(Long targetUserId, DataScopeResult scope) {
        if (dataScopeService.contains(scope, targetUserId)) {
            return;
        }
        throw new AccessDeniedException("无权访问该用户数据");
    }

    /** 写入操作涉及的部门必须全部在数据范围内 */
    private void assertCanWriteDepts(List<Long> deptIds, DataScopeResult scope) {
        if (scope == null || scope.isAll()) {
            return;
        }
        if (deptIds == null || deptIds.isEmpty()) {
            throw new BusinessException("请选择所属部门");
        }
        Set<Long> allowed = scope.getDepartmentIds();
        if (allowed.isEmpty()) {
            throw new AccessDeniedException("当前数据范围不允许创建或调整用户部门");
        }
        for (Long deptId : deptIds) {
            if (deptId != null && !allowed.contains(deptId)) {
                throw new AccessDeniedException("无权在部门 " + deptId + " 下写入用户");
            }
        }
    }

    /** 全量替换用户部门关系，并同步 sys_user.primary_dept_id */
    @Transactional(rollbackFor = Exception.class)
    public void syncDepartments(Long userId, Long primaryDeptId, List<Long> deptIds) {
        if (deptIds == null) {
            throw new BusinessException("请选择所属部门");
        }
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long deptId : deptIds) {
            if (deptId != null) {
                distinct.add(deptId);
            }
        }
        if (distinct.isEmpty()) {
            throw new BusinessException("至少选择一个所属部门");
        }
        for (Long deptId : distinct) {
            Department dept = departmentMapper.selectById(deptId);
            if (dept == null) {
                throw new BusinessException("部门不存在：" + deptId);
            }
            if (dept.getStatus() == null || dept.getStatus() != 1) {
                throw new BusinessException("部门已停用：" + dept.getDeptName());
            }
        }
        Long primary = primaryDeptId == null ? distinct.iterator().next() : primaryDeptId;
        if (!distinct.contains(primary)) {
            throw new BusinessException("主部门必须在所属部门中");
        }

        userDeptMapper.delete(new LambdaQueryWrapper<UserDept>().eq(UserDept::getUserId, userId));
        LocalDateTime now = LocalDateTime.now();
        for (Long deptId : distinct) {
            UserDept relation = new UserDept();
            relation.setUserId(userId);
            relation.setDeptId(deptId);
            relation.setIsPrimary(deptId.equals(primary) ? 1 : 0);
            relation.setCreatedAt(now);
            userDeptMapper.insert(relation);
        }
        User user = userMapper.selectById(userId);
        user.setPrimaryDeptId(primary);
        user.setUpdatedAt(now);
        userMapper.updateById(user);

        // 用户被移出某部门后，立即清理该部门下的角色授权（设计文档 6.4）
        List<UserRole> grants = userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, userId));
        for (UserRole grant : grants) {
            if (grant.getDeptId() != null && !distinct.contains(grant.getDeptId())) {
                userRoleMapper.deleteById(grant.getId());
            }
        }
    }

    /** 便捷重载：按当前会话自动取数据范围 */
    public IPage<UserVO> page(String username, String realName, String roleName, String deptName,
                              Integer status, String startTime, String endTime,
                              Integer pageNum, Integer pageSize) {
        return page(username, realName, roleName, deptName, status, startTime, endTime,
                pageNum, pageSize, dataScopeService.current());
    }

    private void validateStatus(Integer status) {
        if (status == null || (status != 1 && status != 2 && status != 3)) {
            throw new BusinessException("用户状态只能是 1正常 / 2禁用 / 3锁定");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
