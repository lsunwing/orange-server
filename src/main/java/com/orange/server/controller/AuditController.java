package com.orange.server.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.orange.server.entity.SysLoginLog;
import com.orange.server.entity.SysOperationLog;
import com.orange.server.mapper.SysLoginLogMapper;
import com.orange.server.mapper.SysOperationLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 审计日志查询（设计文档第四阶段：登录日志、操作审计）
 * 仅 ADMIN 可见（接口权限码只授予 ADMIN）。
 */
@RestController
@RequestMapping("/api/audit")
@CrossOrigin
public class AuditController {

    @Autowired
    private SysLoginLogMapper loginLogMapper;

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    @PreAuthorize("hasAuthority('API_AUDIT_LOGIN_LIST')")
    @GetMapping("/logins")
    public Map<String, Object> logins(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        LambdaQueryWrapper<SysLoginLog> qw = new LambdaQueryWrapper<>();
        if (username != null && !username.trim().isEmpty()) {
            qw.like(SysLoginLog::getUsername, username.trim());
        }
        if (status != null) {
            qw.eq(SysLoginLog::getStatus, status);
        }
        qw.orderByDesc(SysLoginLog::getLoginTime);
        IPage<SysLoginLog> page = loginLogMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return pageResult(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @PreAuthorize("hasAuthority('API_AUDIT_OPERATION_LIST')")
    @GetMapping("/operations")
    public Map<String, Object> operations(
            @RequestParam(required = false) String operatorName,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Integer success,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        LambdaQueryWrapper<SysOperationLog> qw = new LambdaQueryWrapper<>();
        if (operatorName != null && !operatorName.trim().isEmpty()) {
            qw.like(SysOperationLog::getOperatorName, operatorName.trim());
        }
        if (module != null && !module.trim().isEmpty()) {
            qw.eq(SysOperationLog::getModule, module.trim());
        }
        if (success != null) {
            qw.eq(SysOperationLog::getSuccess, success);
        }
        qw.orderByDesc(SysOperationLog::getOperatedAt);
        IPage<SysOperationLog> page = operationLogMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return pageResult(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    private Map<String, Object> pageResult(Object data, long total, int pageNum, int pageSize) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 200);
        response.put("data", data);
        response.put("total", total);
        response.put("pageNum", pageNum);
        response.put("pageSize", pageSize);
        return response;
    }
}
