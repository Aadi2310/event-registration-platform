package com.aadi.event_registration.auth.service;

import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class LoginRateLimiter {
    private static final Logger log = LoggerFactory.getLogger(LoginRateLimiter.class);
    private final StringRedisTemplate redis;
    private final AppProperties properties;

    public LoginRateLimiter(StringRedisTemplate redis, AppProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public String key(String email, String ip) {
        return "auth:loginfail:" + email + ":" + ip;
    }

    public void rejectIfLocked(String key) {
        try {
            String value = redis.opsForValue().get(key);
            if (value != null && Long.parseLong(value) >= properties.login().maxFailures()) {
                throw limited();
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Login rate limiter unavailable; allowing request ({})", ex.getClass().getSimpleName());
        }
    }

    public void failure(String key) {
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, properties.login().window());
            }
            if (count != null && count >= properties.login().maxFailures()) {
                throw limited();
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Login rate limiter unavailable; allowing request ({})", ex.getClass().getSimpleName());
        }
    }

    public void success(String key) {
        try {
            redis.delete(key);
        } catch (RuntimeException ex) {
            log.warn("Unable to clear login failure counter ({})", ex.getClass().getSimpleName());
        }
    }

    private ApiException limited() {
        Duration window = properties.login().window();
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many login attempts",
                Math.max(1, window.toSeconds()));
    }
}
