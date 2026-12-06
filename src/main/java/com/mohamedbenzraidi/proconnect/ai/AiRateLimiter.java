package com.mohamedbenzraidi.proconnect.ai;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class AiRateLimiter {

    private final Cache<String, AtomicInteger> requests = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            .maximumSize(10_000)
            .build();

    public void checkLimit(UUID userId, String action, int limit){
        String key = userId + ":" + action;

        AtomicInteger counter = requests.get(key, ignored -> new AtomicInteger(0));

        if(counter.incrementAndGet() > limit){
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "AI request limit exceeded. Try again later."
            );
        }
    }



}
