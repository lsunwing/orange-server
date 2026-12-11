package com.orange.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.orange.server.dto.DataScopeResult;
import com.orange.server.dto.UserVO;
import com.orange.server.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    /** 登录账号查询（含密码，只用于认证） */
    User findByUsername(@Param("username") String username);

    /** 用户分页列表，关联部门/角色名称，带数据权限过滤 */
    IPage<UserVO> selectUserPage(Page<?> page,
                                 @Param("username") String username,
                                 @Param("realName") String realName,
                                 @Param("roleName") String roleName,
                                 @Param("deptName") String deptName,
                                 @Param("status") Integer status,
                                 @Param("startTime") String startTime,
                                 @Param("endTime") String endTime,
                                 @Param("scope") DataScopeResult scope);

    /** 数据范围内的全部用户（导出使用，不分页） */
    List<UserVO> selectUsersForExport(@Param("username") String username,
                                      @Param("realName") String realName,
                                      @Param("roleName") String roleName,
                                      @Param("deptName") String deptName,
                                      @Param("status") Integer status,
                                      @Param("startTime") String startTime,
                                      @Param("endTime") String endTime,
                                      @Param("scope") DataScopeResult scope);

    /** 查询某部门下的用户（部门详情使用） */
    List<UserVO> selectUsersByDeptId(@Param("deptId") Long deptId);

    /** 登录成功后记录最后登录时间 */
    @Update("UPDATE sys_user SET last_login_time = #{time} WHERE id = #{id}")
    int updateLastLoginTime(@Param("id") Long id, @Param("time") LocalDateTime time);
}
