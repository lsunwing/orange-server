package com.orange.server.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.entity.DataSource;
import com.orange.server.entity.Department;
import com.orange.server.entity.Role;
import com.orange.server.entity.Task;
import com.orange.server.entity.User;
import com.orange.server.entity.UserDept;
import com.orange.server.entity.UserRole;
import com.orange.server.mapper.DataSourceMapper;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.RoleMapper;
import com.orange.server.mapper.TaskMapper;
import com.orange.server.mapper.UserDeptMapper;
import com.orange.server.mapper.UserMapper;
import com.orange.server.mapper.UserRoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private UserDeptMapper userDeptMapper;

    @Autowired
    private UserRoleMapper userRoleMapper;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private TaskMapper taskMapper;

    @Autowired
    private DataSourceMapper dataSourceMapper;

    @Autowired
    private PermissionSeeder permissionSeeder;

    @Autowired
    private DataScopeSeeder dataScopeSeeder;

    private final Map<String, Long> roleIds = new HashMap<>();
    private final Map<String, Long> deptIds = new HashMap<>();
    private final Map<String, Long> userIds = new HashMap<>();

    @Override
    public void run(String... args) {
        initRoles();
        initDepartments();
        initUsers();
        initRelations();
        permissionSeeder.seed(roleIds);
        dataScopeSeeder.seed(roleIds);
        initDataSources();
        initTasks();
    }

    private void initRoles() {
        String[][] roles = {
                {"管理员", "ADMIN", "系统管理员"},
                {"普通用户", "USER", "普通业务用户"},
                {"审核员", "AUDITOR", "业务审核人员"},
                {"访客", "GUEST", "只读访客"}
        };
        for (String[] item : roles) {
            Role existing = roleMapper.selectOne(
                    new LambdaQueryWrapper<Role>().eq(Role::getRoleCode, item[1]));
            if (existing != null) {
                roleIds.put(item[1], existing.getId());
                continue;
            }
            Role role = new Role();
            role.setRoleName(item[0]);
            role.setRoleCode(item[1]);
            role.setDescription(item[2]);
            role.setRoleType(1);
            role.setStatus(1);
            role.setSort(roleIds.size() + 1);
            roleMapper.insert(role);
            roleIds.put(item[1], role.getId());
        }
    }

    private void initDepartments() {
        String[][] departments = {
                {"研发部", "DEV", "1"},
                {"运营部", "OPS", "2"},
                {"财务部", "FIN", "3"},
                {"市场部", "MKT", "4"},
                {"人事部", "HR", "5"}
        };
        for (String[] item : departments) {
            Department existing = departmentMapper.selectOne(
                    new LambdaQueryWrapper<Department>().eq(Department::getDeptCode, item[1]));
            if (existing != null) {
                deptIds.put(item[1], existing.getId());
                continue;
            }
            Department dept = new Department();
            dept.setParentId(0L);
            dept.setDeptCode(item[1]);
            dept.setDeptName(item[0]);
            dept.setSort(Integer.parseInt(item[2]));
            dept.setStatus(1);
            dept.setDeleted(0);
            departmentMapper.insert(dept);
            dept.setDeptPath("/" + dept.getId() + "/");
            departmentMapper.updateById(dept);
            deptIds.put(item[1], dept.getId());
        }
    }

    private void initUsers() {
        String[][] users = {
                {"admin", "系统管理员", "13800000001", "1"},
                {"zhangsan", "张三", "13800000002", "1"},
                {"lisi", "李四", "13800000003", "1"},
                {"wangwu", "王五", "13800000004", "1"},
                {"zhaoliu", "赵六", "13800000005", "2"}
        };
        String encoded = passwordEncoder.encode("123456");
        for (String[] item : users) {
            User existing = userMapper.findByUsername(item[0]);
            if (existing != null) {
                userIds.put(item[0], existing.getId());
                continue;
            }
            User user = new User();
            user.setUsername(item[0]);
            user.setRealName(item[1]);
            user.setPhone(item[2]);
            user.setStatus(Integer.parseInt(item[3]));
            user.setPassword(encoded);
            user.setDeleted(0);
            userMapper.insert(user);
            userIds.put(item[0], user.getId());
        }
    }

    /** 演示多部门归属与部门维度角色授权 */
    private void initRelations() {
        String[][] userDepts = {
                {"admin", "DEV", "OPS"},
                {"zhangsan", "OPS", "DEV"},
                {"lisi", "FIN"},
                {"wangwu", "MKT"},
                {"zhaoliu", "HR"}
        };
        for (String[] item : userDepts) {
            Long userId = userIds.get(item[0]);
            if (userId == null) {
                continue;
            }
            long count = userDeptMapper.selectCount(
                    new LambdaQueryWrapper<UserDept>().eq(UserDept::getUserId, userId));
            if (count > 0) {
                continue;
            }
            for (int i = 1; i < item.length; i++) {
                Long deptId = deptIds.get(item[i]);
                if (deptId == null) {
                    continue;
                }
                UserDept relation = new UserDept();
                relation.setUserId(userId);
                relation.setDeptId(deptId);
                relation.setIsPrimary(i == 1 ? 1 : 0);
                relation.setCreatedAt(LocalDateTime.now());
                userDeptMapper.insert(relation);
            }
            User user = userMapper.selectById(userId);
            user.setPrimaryDeptId(deptIds.get(item[1]));
            userMapper.updateById(user);
        }

        // {账号, 角色编码, 授权部门编码（null 表示全局角色）}
        String[][] userRoles = {
                {"admin", "ADMIN", null},
                {"zhangsan", "USER", "OPS"},
                {"zhangsan", "AUDITOR", "DEV"},
                {"lisi", "AUDITOR", null},
                {"wangwu", "USER", null},
                {"zhaoliu", "GUEST", null}
        };
        for (String[] item : userRoles) {
            Long userId = userIds.get(item[0]);
            Long roleId = roleIds.get(item[1]);
            Long deptId = item[2] == null ? null : deptIds.get(item[2]);
            if (userId == null || roleId == null) {
                continue;
            }
            LambdaQueryWrapper<UserRole> wrapper = new LambdaQueryWrapper<UserRole>()
                    .eq(UserRole::getUserId, userId)
                    .eq(UserRole::getRoleId, roleId);
            if (deptId == null) {
                // 全局角色 dept_id 为 NULL，必须用 IS NULL 判断，eq(null) 永远不成立
                wrapper.isNull(UserRole::getDeptId);
            } else {
                wrapper.eq(UserRole::getDeptId, deptId);
            }
            long count = userRoleMapper.selectCount(wrapper);
            if (count > 0) {
                continue;
            }
            UserRole grant = new UserRole();
            grant.setUserId(userId);
            grant.setRoleId(roleId);
            grant.setDeptId(deptId);
            grant.setCreatedAt(LocalDateTime.now());
            userRoleMapper.insert(grant);
        }
    }

    private void initDataSources() {
        if (dataSourceMapper.selectCount(null) == 0) {
            DataSource ds1 = new DataSource();
            ds1.setId(1001L);
            ds1.setDataName("省交建局报告源");
            ds1.setOwnerType("periodic");
            ds1.setTaskType("report");
            ds1.setStatus(1);
            dataSourceMapper.insert(ds1);

            DataSource ds2 = new DataSource();
            ds2.setId(1002L);
            ds2.setDataName("企查查失信核查源");
            ds2.setOwnerType("manual");
            ds2.setTaskType("warning");
            ds2.setStatus(1);
            dataSourceMapper.insert(ds2);
        }
    }

    private void initTasks() {
        if (taskMapper.selectCount(null) == 0) {
            Task t1 = new Task();
            t1.setTaskName("用户积分补偿");
            t1.setTaskType("manual");
            t1.setTaskCode("MANUAL_USER_POINT_COMPENSATE");
            t1.setDataSourceId(1001L);
            t1.setStatus("ready");
            t1.setLastRunTime("-");
            taskMapper.insert(t1);

            Task t2 = new Task();
            t2.setTaskName("销售日报汇总");
            t2.setTaskType("periodic");
            t2.setTaskCode("PERIODIC_SALE_DAILY_SUMMARY");
            t2.setPeriodicTaskType("report");
            t2.setDataId(1001L);
            t2.setCycleType("day");
            t2.setScheduleTime("09:00:00");
            t2.setStatus("running");
            t2.setLastRunTime("2026-03-21 09:00:00");
            taskMapper.insert(t2);

            Task t3 = new Task();
            t3.setTaskName("库存风险扫描");
            t3.setTaskType("periodic");
            t3.setTaskCode("PERIODIC_STOCK_RISK_SCAN");
            t3.setPeriodicTaskType("warning");
            t3.setDataId(1002L);
            t3.setCycleType("week");
            t3.setCycleValues("[1,3,5]");
            t3.setScheduleTime("22:30:00");
            t3.setStatus("paused");
            t3.setLastRunTime("2026-03-20 22:30:00");
            taskMapper.insert(t3);
        }
    }
}
