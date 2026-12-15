package com.aadi.event_registration.common;

import com.aadi.event_registration.common.util.RedisJobLock;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisJobLockUnitTest {
    @SuppressWarnings("unchecked")
    @Test
    void heldLockSkipsTheScheduledWork() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq("lock:job:reminder"), anyString(), eq(Duration.ofMinutes(5))))
                .thenReturn(false);
        RedisJobLock lock = new RedisJobLock(redis);
        Runnable task = mock(Runnable.class);

        assertFalse(lock.run("reminder", Duration.ofMinutes(5), task));

        verifyNoInteractions(task);
        verify(redis, never()).execute(any(RedisScript.class), anyList(), any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void acquiredLockRunsTheWorkAndReleasesTheLock() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq("lock:job:reminder"), anyString(), eq(Duration.ofMinutes(5))))
                .thenReturn(true);
        when(redis.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);
        RedisJobLock lock = new RedisJobLock(redis);
        Runnable task = mock(Runnable.class);

        assertTrue(lock.run("reminder", Duration.ofMinutes(5), task));

        verify(task).run();
        verify(redis).execute(any(RedisScript.class), eq(java.util.List.of("lock:job:reminder")), anyString());
    }

    @SuppressWarnings("unchecked")
    @Test
    void taskFailureStillReleasesTheAcquiredLock() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq("lock:job:reminder"), anyString(), eq(Duration.ofMinutes(5))))
                .thenReturn(true);
        when(redis.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);
        RedisJobLock lock = new RedisJobLock(redis);
        Runnable task = () -> { throw new IllegalStateException("boom"); };

        assertThrows(IllegalStateException.class, () -> lock.run("reminder", Duration.ofMinutes(5), task));

        verify(redis).execute(any(RedisScript.class), eq(java.util.List.of("lock:job:reminder")), anyString());
    }
}
