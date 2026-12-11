package com.orange.server.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 与会话配置（application.yml 中 security.jwt / security.session）
 * 通过启动类 @EnableConfigurationProperties(JwtProperties.class) 注册并绑定。
 */
@ConfigurationProperties(prefix = "security")
public class JwtProperties {

    private Jwt jwt = new Jwt();
    private Session session = new Session();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Session getSession() {
        return session;
    }

    public void setSession(Session session) {
        this.session = session;
    }

    public static class Jwt {
        /** HMAC 密钥，长度必须 >= 32 字节 */
        private String secret = "orange-server-default-jwt-secret-key-please-override-in-prod";
        /** 令牌有效期（毫秒） */
        private long expirationMs = 7200000L;
        private String issuer = "orange-server";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }
    }

    public static class Session {
        private String keyPrefix = "auth:session:";
        private long ttlSeconds = 7200L;

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }
    }
}
