package com.neutec.blogadmin.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 使用 Caffeine Cache 管理登入 Session（key -> userId）。
 * 採用 expireAfterAccess 滑動過期機制：每次合法請求存取 (Retouch) 皆會重新刷新 TTL 為 30 分鐘。
 */
@Component
public class TokenSessionCache {

    private static final String KEY_PREFIX = "auth:session:";

    private final long ttlMinutes;
    private final Cache<String, Long> sessionCache;

    public TokenSessionCache(@Value("${app.jwt.ttl-minutes:30}") long ttlMinutes) {
        this.ttlMinutes = ttlMinutes;
        this.sessionCache = Caffeine.newBuilder()
                .expireAfterAccess(ttlMinutes, TimeUnit.MINUTES)
                .maximumSize(10_000)
                .build();
    }

    public String createSession(Long userId) {
        String cacheKey = KEY_PREFIX + UUID.randomUUID();
        sessionCache.put(cacheKey, userId);
        return cacheKey;
    }

    /**
     * 查詢快取鍵對應的資料庫使用者 ID；命中時 Caffeine expireAfterAccess 會自動刷新 TTL。
     */
    public Optional<Long> getUserIdAndRefresh(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(sessionCache.getIfPresent(cacheKey));
    }

    public void invalidate(String cacheKey) {
        if (cacheKey != null && !cacheKey.isBlank()) {
            sessionCache.invalidate(cacheKey);
        }
    }

    public long getTtlSeconds() {
        return TimeUnit.MINUTES.toSeconds(ttlMinutes);
    }
}
