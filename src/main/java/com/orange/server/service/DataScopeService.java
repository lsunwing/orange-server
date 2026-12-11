package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.dto.DataScopeResult;
import com.orange.server.entity.Department;
import com.orange.server.mapper.DataScopeGrantMapper;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.UserDeptMapper;
import com.orange.server.security.CurrentUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 数据权限计算组件（设计文档 6.2）
 * 全局角色 + 当前工作部门角色的有效范围取并集；任一角色为全部数据则整体为全部。
 * 无数据范围配置时默认拒绝（返回 empty 结果），不默认放行。
 */
@Service
public class DataScopeService {

    @Autowired
    private DataScopeGrantMapper dataScopeGrantMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private UserDeptMapper userDeptMapper;

    /** 从 SecurityContext 取当前会话计算数据范围 */
    public DataScopeResult current() {
        CurrentUser currentUser = CurrentUser.get();
        if (currentUser == null) {
            return empty(null);
        }
        return calculate(currentUser.getUserId(), currentUser.getActiveDeptId());
    }

    public DataScopeResult calculate(Long userId, Long activeDeptId) {
        List<Integer> types = dataScopeGrantMapper.findScopeTypes(userId, activeDeptId);
        if (types == null || types.isEmpty()) {
            return empty(userId);
        }

        DataScopeResult result = new DataScopeResult();
        result.setUserId(userId);

        // 任一角色拥有全部数据，直接短路为全部
        if (types.contains(1)) {
            result.setAll(true);
            return result;
        }
        if (types.contains(4)) {
            result.setSelfOnly(true);
        }
        if (types.contains(2) || types.contains(3)) {
            addDepartmentScope(result, activeDeptId, types.contains(2));
        }
        if (types.contains(5)) {
            for (Long deptId : dataScopeGrantMapper.findAssignedDeptIds(userId, activeDeptId)) {
                result.getDepartmentIds().add(deptId);
            }
        }
        return result;
    }

    /** scope=2 展开当前部门及所有下级；scope=3 仅当前部门 */
    private void addDepartmentScope(DataScopeResult result, Long activeDeptId, boolean includeChildren) {
        if (activeDeptId == null) {
            return;
        }
        Department current = departmentMapper.selectById(activeDeptId);
        if (current == null) {
            return;
        }
        result.getDepartmentIds().add(activeDeptId);
        if (!includeChildren || current.getDeptPath() == null) {
            return;
        }
        List<Department> departments = departmentMapper.selectList(
                new LambdaQueryWrapper<Department>().eq(Department::getDeleted, 0));
        for (Department dept : departments) {
            if (dept.getDeptPath() != null && dept.getDeptPath().startsWith(current.getDeptPath())) {
                result.getDepartmentIds().add(dept.getId());
            }
        }
    }

    /**
     * 目标用户是否落在当前数据范围内：全部通过；本人通过；或其所属部门与允许部门有交集。
     * 用于详情/修改/删除时防止知道 ID 就能越权访问。
     */
    public boolean contains(DataScopeResult scope, Long targetUserId) {
        if (scope == null || targetUserId == null) {
            return false;
        }
        if (scope.isAll()) {
            return true;
        }
        if (scope.isSelfOnly() && scope.getUserId() != null && scope.getUserId().equals(targetUserId)) {
            return true;
        }
        if (!scope.getDepartmentIds().isEmpty()) {
            List<Long> targetDepts = userDeptMapper.selectList(
                    new LambdaQueryWrapper<com.orange.server.entity.UserDept>()
                            .eq(com.orange.server.entity.UserDept::getUserId, targetUserId))
                    .stream().map(com.orange.server.entity.UserDept::getDeptId)
                    .collect(java.util.stream.Collectors.toList());
            for (Long deptId : targetDepts) {
                if (scope.getDepartmentIds().contains(deptId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private DataScopeResult empty(Long userId) {
        DataScopeResult result = new DataScopeResult();
        result.setUserId(userId);
        return result;
    }
}
