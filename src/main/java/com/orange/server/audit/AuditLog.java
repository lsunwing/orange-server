package com.orange.server.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计注解（设计文档 8.3 权限审计）。
 * 标注在 Controller 方法上，切面自动记录操作人、模块、动作、IP、耗时与结果。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    /** 操作模块，如“用户管理” */
    String module();

    /** 操作动作，如“分配角色” */
    String operation();

    /**
     * 目标资源ID的参数名（用于 SpEL 提取，如 "id"）。
     * 为空则不记录目标ID。
     */
    String targetParam() default "";
}
