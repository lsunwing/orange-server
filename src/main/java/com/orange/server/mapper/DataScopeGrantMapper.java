package com.orange.server.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 数据权限计算查询：仅统计当前生效角色（全局角色 + 当前工作部门角色）的数据范围。
 * 角色停用/无数据范围配置时不返回，遵循“无配置默认拒绝”。
 */
@Mapper
public interface DataScopeGrantMapper {

    /** 生效角色的数据范围类型集合 */
    @Select("SELECT DISTINCT s.scope_type FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "JOIN sys_role_data_scope s ON s.role_id = r.id " +
            "WHERE ur.user_id = #{userId} " +
            "AND (ur.dept_id IS NULL OR ur.dept_id = #{activeDeptId}) " +
            "AND r.status = 1 AND r.deleted = 0")
    List<Integer> findScopeTypes(@Param("userId") Long userId,
                                 @Param("activeDeptId") Long activeDeptId);

    /** 生效角色中 scope_type=5 指定的部门集合 */
    @Select("SELECT DISTINCT sd.dept_id FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "JOIN sys_role_data_scope s ON s.role_id = r.id AND s.scope_type = 5 " +
            "JOIN sys_role_data_scope_dept sd ON sd.role_id = r.id " +
            "WHERE ur.user_id = #{userId} " +
            "AND (ur.dept_id IS NULL OR ur.dept_id = #{activeDeptId}) " +
            "AND r.status = 1 AND r.deleted = 0")
    List<Long> findAssignedDeptIds(@Param("userId") Long userId,
                                   @Param("activeDeptId") Long activeDeptId);
}
