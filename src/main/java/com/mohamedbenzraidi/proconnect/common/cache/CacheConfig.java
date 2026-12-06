package com.mohamedbenzraidi.proconnect.common.cache;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(){
        CaffeineCacheManager manager = new CaffeineCacheManager();

        manager.setAllowNullValues(false);

        manager.setCacheNames(List.of());

        manager.registerCustomCache(
                CacheNames.PROFILES,
                buildCache(1000, Duration.ofMinutes(10))
        );

        manager.registerCustomCache(
                CacheNames.OPPORTUNITIES,
                buildCache(100, Duration.ofMinutes(2))
        );

        manager.registerCustomCache(
                CacheNames.OPPORTUNITY_DETAILS,
                buildCache(1000, Duration.ofMinutes(5))
        );

        manager.registerCustomCache(
                CacheNames.AI_PROFILE_REVIEWS,
                buildCache(500, Duration.ofHours(24))
        );

        manager.registerCustomCache(
                CacheNames.AI_JOB_MATCHES,
                buildCache(2000, Duration.ofHours(24))
        );

        return new TransactionAwareCacheManagerProxy(manager);
    }



    private Cache<Object, Object> buildCache(long maximumSize, Duration ttl) {
        return Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(ttl)
                .recordStats()
                .build();
    }


}
