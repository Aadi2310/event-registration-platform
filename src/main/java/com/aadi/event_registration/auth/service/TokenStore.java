package com.aadi.event_registration.auth.service;

import com.aadi.event_registration.common.exception.ApiException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class TokenStore {
    private final StringRedisTemplate redis;

    public TokenStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void store(String purpose, String token, Long userId, Duration ttl) {
        try {
            redis.opsForValue().set(key(purpose, token), userId.toString(), ttl);
        } catch (RuntimeException ex) {
            throw unavailable(ex);
        }
    }

    public Long consume(String purpose, String token) {
        try {
            String value = redis.opsForValue().getAndDelete(key(purpose, token));
            return value == null ? null : Long.valueOf(value);
        } catch (RuntimeException ex) {
            throw unavailable(ex);
        }
    }

    public Long incrementCounter(String key, Duration ttl) {
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) redis.expire(key, ttl);
            return count;
        } catch (RuntimeException ex) {
            throw unavailable(ex);
        }
    }

    private String key(String purpose, String token) {
        return "auth:" + purpose + ":" + TokenHashing.sha256(token);
    }

    private ApiException unavailable(RuntimeException cause) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TOKEN_STORE_UNAVAILABLE",
                "Token service is temporarily unavailable");
    }
}
