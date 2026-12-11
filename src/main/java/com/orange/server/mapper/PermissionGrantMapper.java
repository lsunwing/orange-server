package com.orange.server.mapper;

import com.orange.server.dto.UserRoleVO;
import com.orange.server.dto.UserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限计算查询：全局角色 + 当前工作部门角色
 */
@Mapper
public interface PermissionGrantMapper {

    /** 当前生效的角色编码（全局角色 + 当前部门角色） */
    @Select("SELECT r.role_code FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} " +
            "AND (ur.dept_id IS NULL OR ur.dept_id = #{activeDeptId}) " +
            "AND r.status = 1 AND r.deleted = 0 " +
            "ORDER BY r.sort, r.id")
    List<String> findRoleCodes(@Param("userId") Long userId, @Param("activeDeptId") Long activeDeptId);

    /** 按类型取当前生效的权限编码：1目录 2菜单 3按钮 4接口 */
    @Select("SELECT DISTINCT p.permission_code FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "JOIN sys_role_permission rp ON rp.role_id = r.id " +
            "JOIN sys_permission p ON p.id = rp.permission_id " +
            "WHERE ur.user_id = #{userId} " +
            "AND (ur.dept_id IS NULL OR ur.dept_id = #{activeDeptId}) " +
            "AND r.status = 1 AND r.deleted = 0 " +
            "AND p.status = 1 AND p.deleted = 0 " +
            "AND p.permission_type = #{type}")
    List<String> findPermissionCodes(@Param("userId") Long userId,
                                     @Param("activeDeptId") Long activeDeptId,
                                     @Param("type") Integer type);

    /** 用户的角色授权明细（含部门名称） */
    @Select("SELECT ur.id AS id, ur.role_id AS role_id, r.role_code AS role_code, " +
            "r.role_name AS role_name, ur.dept_id AS dept_id, d.dept_name AS dept_name " +
            "FROM sys_user_role ur " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "LEFT JOIN sys_department d ON d.id = ur.dept_id " +
            "WHERE ur.user_id = #{userId} AND r.deleted = 0 " +
            "ORDER BY ur.dept_id, r.id")
    List<UserRoleVO> findUserRoleGrants(@Param("userId") Long userId);

    /** 拥有指定角色的用户 */
    @Select("SELECT u.id, u.username, u.real_name AS real_name, u.phone, u.status " +
            "FROM sys_user u " +
            "JOIN sys_user_role ur ON ur.user_id = u.id " +
            "WHERE ur.role_id = #{roleId} AND u.deleted = 0 " +
            "ORDER BY u.id")
    List<UserVO> findUsersByRoleId(@Param("roleId") Long roleId);

    /** 拥有指定角色的用户ID（缓存失效用） */
    @Select("SELECT DISTINCT user_id FROM sys_user_role WHERE role_id = #{roleId}")
    List<Long> findUserIdsByRoleId(@Param("roleId") Long roleId);

    /** 用户的角色ID列表（缓存失效用） */
    @Select("SELECT DISTINCT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> findRoleIdsByUserId(@Param("userId") Long userId);

    /** 全部有效用户ID（部门组织调整时全局失效用） */
    @Select("SELECT id FROM sys_user WHERE deleted = 0")
    List<Long> findAllUserIds();
}
