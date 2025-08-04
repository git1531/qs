package com.techstar.ai.iqs.utils;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class TimeoutLockManager {

    // key: 超时时间秒，value: 对应Cache实例
    private final Map<Long, Cache<String, Boolean>> caches = new ConcurrentHashMap<>();

    /**
     * 尝试加锁
     * @param key 锁ID
     * @param timeoutSeconds 该锁超时时间（秒）
     * @return 是否加锁成功
     */
    public synchronized boolean tryLock(String key, long timeoutSeconds) {
        Cache<String, Boolean> cache = caches.computeIfAbsent(timeoutSeconds, t ->
                CacheBuilder.newBuilder()
                        .expireAfterWrite(t, TimeUnit.SECONDS)
                        .build()
        );

        Boolean existing = cache.getIfPresent(key);
        if (existing != null) {
            return false;
        }
        cache.put(key, true);
        return true;
    }

    /**
     * 释放锁
     */
    public void unlock(String key) {
        for (Cache<String, Boolean> cache : caches.values()) {
            cache.invalidate(key);
        }
    }

    /**
     * 是否锁定
     */
    public boolean isLocked(String key) {
        for (Cache<String, Boolean> cache : caches.values()) {
            if (cache.getIfPresent(key) != null) {
                return true;
            }
        }
        return false;
    }
}


