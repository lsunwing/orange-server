package com.orange.server.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 删除前的引用检查（部门/角色），避免产生悬空授权
 */
@Mapper
public interface RelationCheckMapper {

    @Select("SELECT COUNT(*) FROM sys_department WHERE parent_id = #{deptId} AND deleted = 0")
    int countChildDepartments(@Param("deptId") Long deptId);

    @Select("SELECT COUNT(*) FROM sys_user_dept WHERE dept_id = #{deptId}")
    int countDeptUsers(@Param("deptId") Long deptId);

    @Select("SELECT COUNT(*) FROM sys_user_role WHERE dept_id = #{deptId}")
    int countDeptRoleGrants(@Param("deptId") Long deptId);

    @Select("SELECT COUNT(*) FROM sys_role_data_scope_dept WHERE dept_id = #{deptId}")
    int countDeptScopeRefs(@Param("deptId") Long deptId);

    @Select("SELECT COUNT(*) FROM sys_user_role WHERE role_id = #{roleId}")
    int countRoleUsers(@Param("roleId") Long roleId);

    @Select("SELECT COUNT(*) FROM sys_role_permission WHERE role_id = #{roleId}")
    int countRolePermissions(@Param("roleId") Long roleId);

    @Select("SELECT COUNT(*) FROM sys_role_data_scope WHERE role_id = #{roleId}")
    int countRoleScopes(@Param("roleId") Long roleId);

    @Select("SELECT r.role_code FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND r.deleted = 0 AND r.status = 1")
    List<String> findRoleCodesByUserId(@Param("userId") Long userId);
}
