package com.aadi.event_registration.common.util;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
public class RedisJobLock {
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
    private final StringRedisTemplate redis;

    public RedisJobLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean run(String jobName, Duration ttl, Runnable task) {
        String lockKey = "lock:job:" + jobName;
        String token = UUID.randomUUID().toString();
        Boolean acquired = redis.opsForValue().setIfAbsent(lockKey, token, ttl);
        if (!Boolean.TRUE.equals(acquired)) return false;
        try {
            task.run();
            return true;
        } finally {
            redis.execute(RELEASE_SCRIPT, List.of(lockKey), token);
        }
    }
}
