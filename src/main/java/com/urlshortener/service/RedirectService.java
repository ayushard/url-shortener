package com.urlshortener.service;

import com.urlshortener.domain.entity.Url;
import com.urlshortener.dto.UrlCacheDto;
import com.urlshortener.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedirectService {

    private final UrlRepository urlRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    public UrlCacheDto getUrlForRedirect(String shortCode) {
        String cacheKey = "url:" + shortCode;
        Object cachedObj = redisTemplate.opsForValue().get(cacheKey);

        if (cachedObj instanceof UrlCacheDto cachedDto) {
            return cachedDto;
        }

        Url url = findUrlByCode(shortCode)
                .orElseThrow(() -> new IllegalArgumentException("URL not found"));

        validateRedirectable(url);

        UrlCacheDto dto = new UrlCacheDto(url.getId(), url.getLongUrl());
        redisTemplate.opsForValue().set(cacheKey, dto, 1, TimeUnit.DAYS);
        
        return dto;
    }
    
    public void invalidateCache(String shortCode) {
        redisTemplate.delete("url:" + shortCode);
    }

    private Optional<Url> findUrlByCode(String shortCode) {
        return urlRepository.findByShortCodeOrCustomAlias(shortCode);
    }

    private void validateRedirectable(Url url) {
        if (!Boolean.TRUE.equals(url.getIsActive())) {
            throw new IllegalArgumentException("URL is inactive");
        }

        if (url.getExpiresAt() != null && url.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("URL has expired");
        }
    }
}
