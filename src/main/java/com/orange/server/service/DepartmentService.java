package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.DepartmentTreeNode;
import com.orange.server.dto.UserVO;
import com.orange.server.entity.Department;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.RelationCheckMapper;
import com.orange.server.mapper.UserMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DepartmentService {

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RelationCheckMapper relationCheckMapper;

    public List<Department> findAll() {
        List<Department> list = departmentMapper.selectList(null);
        list.sort(Comparator.comparing(Department::getParentId, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Department::getSort, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Department::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
        return list;
    }

    public Department findById(Long id) {
        return departmentMapper.selectById(id);
    }

    /** 完整部门树 */
    public List<DepartmentTreeNode> tree() {
        List<Department> all = findAll();
        Map<Long, DepartmentTreeNode> nodeMap = new LinkedHashMap<>();
        for (Department dept : all) {
            DepartmentTreeNode node = new DepartmentTreeNode();
            BeanUtils.copyProperties(dept, node);
            nodeMap.put(dept.getId(), node);
        }
        List<DepartmentTreeNode> roots = new ArrayList<>();
        for (Department dept : all) {
            DepartmentTreeNode node = nodeMap.get(dept.getId());
            DepartmentTreeNode parent = dept.getParentId() == null ? null : nodeMap.get(dept.getParentId());
            if (parent != null && !parent.getId().equals(node.getId())) {
                parent.getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    /** 指定部门的直接下级 */
    public List<DepartmentTreeNode> children(Long parentId) {
        DepartmentTreeNode node = findNode(tree(), parentId);
        return node == null ? new ArrayList<>() : node.getChildren();
    }

    private DepartmentTreeNode findNode(List<DepartmentTreeNode> nodes, Long id) {
        for (DepartmentTreeNode node : nodes) {
            if (node.getId().equals(id)) {
                return node;
            }
            DepartmentTreeNode found = findNode(node.getChildren(), id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public Department create(Department dept) {
        if (dept.getDeptCode() == null || dept.getDeptCode().trim().isEmpty()) {
            throw new BusinessException("部门编码不能为空");
        }
        if (dept.getDeptName() == null || dept.getDeptName().trim().isEmpty()) {
            throw new BusinessException("部门名称不能为空");
        }
        if (countByCode(dept.getDeptCode().trim(), null) > 0) {
            throw new BusinessException("部门编码已存在");
        }
        if (dept.getParentId() == null) {
            dept.setParentId(0L);
        }
        if (dept.getParentId() != 0 && findById(dept.getParentId()) == null) {
            throw new BusinessException("上级部门不存在");
        }
        if (dept.getStatus() == null) {
            dept.setStatus(1);
        }
        validateStatus(dept.getStatus());

        dept.setDeptCode(dept.getDeptCode().trim());
        dept.setDeptName(dept.getDeptName().trim());
        LocalDateTime now = LocalDateTime.now();
        dept.setCreatedAt(now);
        dept.setUpdatedAt(now);
        dept.setDeleted(0);
        departmentMapper.insert(dept);

        dept.setDeptPath(buildPath(dept.getParentId(), dept.getId()));
        departmentMapper.updateById(dept);
        return dept;
    }

    @Transactional(rollbackFor = Exception.class)
    public Department update(Long id, Department form) {
        Department dept = findById(id);
        if (dept == null) {
            throw new BusinessException("部门不存在");
        }
        if (form.getDeptCode() != null && !form.getDeptCode().trim().isEmpty()
                && countByCode(form.getDeptCode().trim(), id) > 0) {
            throw new BusinessException("部门编码已存在");
        }
        if (form.getDeptCode() != null && !form.getDeptCode().trim().isEmpty()) {
            dept.setDeptCode(form.getDeptCode().trim());
        }
        if (form.getDeptName() != null && !form.getDeptName().trim().isEmpty()) {
            dept.setDeptName(form.getDeptName().trim());
        }
        if (form.getSort() != null) {
            dept.setSort(form.getSort());
        }
        if (form.getLeaderUserId() != null) {
            dept.setLeaderUserId(form.getLeaderUserId() == 0 ? null : form.getLeaderUserId());
        }
        if (form.getStatus() != null) {
            validateStatus(form.getStatus());
            dept.setStatus(form.getStatus());
        }

        Long newParentId = form.getParentId() == null ? dept.getParentId() : form.getParentId();
        boolean parentChanged = !java.util.Objects.equals(newParentId, dept.getParentId());
        if (parentChanged) {
            if (newParentId != 0) {
                Department parent = findById(newParentId);
                if (parent == null) {
                    throw new BusinessException("上级部门不存在");
                }
                if (parent.getDeptPath() != null && parent.getDeptPath().contains("/" + id + "/")) {
                    throw new BusinessException("不能将部门移动到自己的下级部门");
                }
            }
            dept.setParentId(newParentId);
        }
        dept.setUpdatedAt(LocalDateTime.now());
        departmentMapper.updateById(dept);

        if (parentChanged) {
            rebuildAllPaths();
        }
        return departmentMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Department dept = findById(id);
        if (dept == null) {
            throw new BusinessException("部门不存在");
        }
        if (relationCheckMapper.countChildDepartments(id) > 0) {
            throw new BusinessException("存在下级部门，禁止删除");
        }
        if (relationCheckMapper.countDeptUsers(id) > 0) {
            throw new BusinessException("存在关联用户，禁止删除");
        }
        if (relationCheckMapper.countDeptRoleGrants(id) > 0) {
            throw new BusinessException("存在角色授权，禁止删除");
        }
        if (relationCheckMapper.countDeptScopeRefs(id) > 0) {
            throw new BusinessException("存在数据权限引用，禁止删除");
        }
        departmentMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        Department dept = findById(id);
        if (dept == null) {
            throw new BusinessException("部门不存在");
        }
        validateStatus(status);
        dept.setStatus(status);
        dept.setUpdatedAt(LocalDateTime.now());
        departmentMapper.updateById(dept);
    }

    public List<UserVO> users(Long deptId) {
        if (findById(deptId) == null) {
            throw new BusinessException("部门不存在");
        }
        return userMapper.selectUsersByDeptId(deptId);
    }

    private long countByCode(String code, Long excludeId) {
        LambdaQueryWrapper<Department> wrapper = new LambdaQueryWrapper<Department>()
                .eq(Department::getDeptCode, code);
        if (excludeId != null) {
            wrapper.ne(Department::getId, excludeId);
        }
        return departmentMapper.selectCount(wrapper);
    }

    /** 根据上级部门生成路径：上级路径 + 自身ID + / */
    private String buildPath(Long parentId, Long selfId) {
        if (parentId == null || parentId == 0) {
            return "/" + selfId + "/";
        }
        Department parent = findById(parentId);
        String parentPath = parent == null || parent.getDeptPath() == null ? "/" : parent.getDeptPath();
        return parentPath + selfId + "/";
    }

    /** 部门移动后同步刷新所有下级路径 */
    private void rebuildAllPaths() {
        List<Department> all = findAll();
        Map<Long, Department> map = all.stream()
                .collect(Collectors.toMap(Department::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
        Map<Long, List<Department>> childrenMap = new HashMap<>();
        for (Department dept : all) {
            Long parentId = dept.getParentId() == null ? 0L : dept.getParentId();
            childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(dept);
        }
        Set<Long> visited = new HashSet<>();
        for (Department root : all) {
            boolean isRoot = root.getParentId() == null || root.getParentId() == 0
                    || !map.containsKey(root.getParentId());
            if (isRoot) {
                refreshPath(root, "/", childrenMap, visited);
            }
        }
    }

    private void refreshPath(Department dept, String parentPath,
                             Map<Long, List<Department>> childrenMap, Set<Long> visited) {
        if (!visited.add(dept.getId())) {
            return;
        }
        String path = parentPath + dept.getId() + "/";
        if (!path.equals(dept.getDeptPath())) {
            dept.setDeptPath(path);
            dept.setUpdatedAt(LocalDateTime.now());
            departmentMapper.updateById(dept);
        }
        List<Department> children = childrenMap.getOrDefault(dept.getId(), new ArrayList<>());
        children.sort(Comparator.comparing(Department::getId));
        for (Department child : children) {
            refreshPath(child, path, childrenMap, visited);
        }
    }

    private void validateStatus(Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("部门状态只能是 1正常 / 0停用");
        }
    }
}
