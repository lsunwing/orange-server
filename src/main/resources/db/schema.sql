-- ============================================================
-- 用户管理模块基础表结构（设计文档第一、三章 / 第九条第一阶段）
-- 适用 MySQL 8.0，可重复执行（IF NOT EXISTS）
-- 权限相关表在第一阶段建好，第二阶段开始启用
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_department (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '部门ID',
    parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '上级部门ID，0表示顶级',
    dept_code VARCHAR(64) NOT NULL COMMENT '部门编码',
    dept_name VARCHAR(128) NOT NULL COMMENT '部门名称',
    dept_path VARCHAR(1024) NOT NULL DEFAULT '/' COMMENT '部门路径，如 /1/10/101/',
    sort INT NOT NULL DEFAULT 0 COMMENT '排序',
    leader_user_id BIGINT DEFAULT NULL COMMENT '部门负责人用户ID',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1正常 0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dept_code (dept_code),
    KEY idx_parent_id (parent_id),
    KEY idx_dept_path (dept_path(255)),
    KEY idx_leader (leader_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织部门表';

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(64) NOT NULL COMMENT '登录账号',
    password VARCHAR(255) NOT NULL COMMENT '密码哈希（BCrypt）',
    real_name VARCHAR(64) NOT NULL COMMENT '真实姓名',
    phone VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    email VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    avatar VARCHAR(512) DEFAULT NULL COMMENT '头像',
    primary_dept_id BIGINT DEFAULT NULL COMMENT '主部门ID',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1正常 2禁用 3锁定',
    last_login_time DATETIME DEFAULT NULL COMMENT '最后登录时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_primary_dept (primary_dept_id),
    KEY idx_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

CREATE TABLE IF NOT EXISTS sys_user_dept (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    dept_id BIGINT NOT NULL COMMENT '部门ID',
    is_primary TINYINT NOT NULL DEFAULT 0 COMMENT '是否主部门：1是 0否',
    primary_user_key BIGINT GENERATED ALWAYS AS (
        CASE WHEN is_primary = 1 THEN user_id ELSE NULL END
    ) STORED COMMENT '主部门唯一键，保证一个用户最多一个主部门',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_dept (user_id, dept_id),
    UNIQUE KEY uk_user_primary_dept (primary_user_key),
    KEY idx_dept_user (dept_id, user_id),
    CONSTRAINT fk_user_dept_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_user_dept_dept FOREIGN KEY (dept_id) REFERENCES sys_department(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户部门关联表';

CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_code VARCHAR(64) NOT NULL COMMENT '角色编码',
    role_name VARCHAR(128) NOT NULL COMMENT '角色名称',
    description VARCHAR(512) DEFAULT NULL COMMENT '角色描述',
    role_type TINYINT NOT NULL DEFAULT 1 COMMENT '1系统预置角色 2自定义角色',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0停用',
    sort INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统角色表';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    dept_id BIGINT DEFAULT NULL COMMENT '授权部门ID，NULL表示全局角色',
    scope_key BIGINT GENERATED ALWAYS AS (IFNULL(dept_id, 0)) STORED COMMENT '授权范围唯一键',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role_scope (user_id, role_id, scope_key),
    KEY idx_role_user (role_id, user_id),
    KEY idx_user_dept (user_id, dept_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
    CONSTRAINT fk_user_role_dept FOREIGN KEY (dept_id) REFERENCES sys_department(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

CREATE TABLE IF NOT EXISTS sys_permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '父权限ID',
    permission_code VARCHAR(128) NOT NULL COMMENT '权限编码',
    permission_name VARCHAR(128) NOT NULL COMMENT '权限名称',
    permission_type TINYINT NOT NULL COMMENT '1目录 2菜单 3按钮 4接口',
    resource VARCHAR(255) DEFAULT NULL COMMENT '资源标识',
    route_path VARCHAR(255) DEFAULT NULL COMMENT '前端路由路径',
    component VARCHAR(255) DEFAULT NULL COMMENT '前端组件路径',
    icon VARCHAR(128) DEFAULT NULL COMMENT '菜单图标',
    api_method VARCHAR(16) DEFAULT NULL COMMENT '接口HTTP方法',
    api_path VARCHAR(255) DEFAULT NULL COMMENT '接口路径',
    sort INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0停用',
    description VARCHAR(512) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (permission_code),
    KEY idx_parent_id (parent_id),
    KEY idx_permission_type (permission_type),
    KEY idx_api (api_method, api_path)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统权限资源表';

CREATE TABLE IF NOT EXISTS sys_role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_id, permission_id),
    KEY idx_permission_role (permission_id, role_id),
    CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
    CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES sys_permission(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联表';

CREATE TABLE IF NOT EXISTS sys_role_data_scope (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL COMMENT '角色ID',
    scope_type TINYINT NOT NULL COMMENT '1全部 2本部门及下级 3本部门 4本人 5指定部门',
    description VARCHAR(512) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_scope (role_id),
    CONSTRAINT fk_role_scope_role FOREIGN KEY (role_id) REFERENCES sys_role(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色数据权限规则表';

CREATE TABLE IF NOT EXISTS sys_role_data_scope_dept (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL COMMENT '角色ID',
    dept_id BIGINT NOT NULL COMMENT '允许访问的部门ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_dept (role_id, dept_id),
    KEY idx_dept_role (dept_id, role_id),
    CONSTRAINT fk_scope_dept_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
    CONSTRAINT fk_scope_dept_department FOREIGN KEY (dept_id) REFERENCES sys_department(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色指定部门数据范围';

CREATE TABLE IF NOT EXISTS sys_user_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    token_id VARCHAR(128) NOT NULL COMMENT '会话Token ID',
    device_info VARCHAR(512) DEFAULT NULL COMMENT '设备信息',
    ip_address VARCHAR(64) DEFAULT NULL COMMENT '登录IP',
    expires_at DATETIME NOT NULL COMMENT '过期时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_id (token_id),
    KEY idx_user_id (user_id),
    KEY idx_expires_at (expires_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户登录会话表';

-- ============================================================
-- 第四阶段：审计表
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_login_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    user_id BIGINT DEFAULT NULL COMMENT '用户ID（登录失败时可能为空）',
    username VARCHAR(64) NOT NULL COMMENT '登录账号',
    ip_address VARCHAR(64) DEFAULT NULL COMMENT '登录IP',
    device_info VARCHAR(512) DEFAULT NULL COMMENT '设备信息(User-Agent)',
    login_type TINYINT NOT NULL DEFAULT 1 COMMENT '1账号密码 2令牌刷新',
    status TINYINT NOT NULL COMMENT '1成功 0失败',
    fail_reason VARCHAR(255) DEFAULT NULL COMMENT '失败原因',
    login_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登录时间',
    PRIMARY KEY (id),
    KEY idx_ll_username (username),
    KEY idx_ll_user (user_id),
    KEY idx_ll_time (login_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录日志表';

CREATE TABLE IF NOT EXISTS sys_operation_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    operator_id BIGINT DEFAULT NULL COMMENT '操作人ID',
    operator_name VARCHAR(64) DEFAULT NULL COMMENT '操作人账号',
    module VARCHAR(64) NOT NULL COMMENT '操作模块',
    operation VARCHAR(128) NOT NULL COMMENT '操作动作',
    method VARCHAR(255) DEFAULT NULL COMMENT '请求方法签名',
    request_uri VARCHAR(512) DEFAULT NULL COMMENT '请求URI',
    ip_address VARCHAR(64) DEFAULT NULL COMMENT '操作IP',
    target_id VARCHAR(64) DEFAULT NULL COMMENT '目标资源ID',
    before_value TEXT DEFAULT NULL COMMENT '变更前内容摘要',
    after_value TEXT DEFAULT NULL COMMENT '变更后内容摘要',
    success TINYINT NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
    error_msg VARCHAR(512) DEFAULT NULL COMMENT '失败信息',
    cost_ms BIGINT DEFAULT NULL COMMENT '耗时(毫秒)',
    operated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_ol_operator (operator_id),
    KEY idx_ol_module (module),
    KEY idx_ol_time (operated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作审计日志表';
