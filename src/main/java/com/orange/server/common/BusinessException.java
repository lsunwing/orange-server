package com.orange.server.common;

/**
 * 业务校验异常，统一转成 HTTP 400 + {code:400, message}
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
