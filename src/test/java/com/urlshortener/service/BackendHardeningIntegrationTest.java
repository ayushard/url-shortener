package com.urlshortener.service;

import com.urlshortener.AbstractIntegrationTest;
import com.urlshortener.domain.entity.Url;
import com.urlshortener.domain.entity.User;
import com.urlshortener.domain.enums.Role;
import com.urlshortener.dto.AnalyticsEventDTO;
import com.urlshortener.dto.UrlCacheDto;
import com.urlshortener.dto.UrlRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.repository.AnalyticsEventRepository;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BackendHardeningIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private UrlService urlService;

    @Autowired
    private RedirectService redirectService;

    @Autowired
    private AnalyticsListener analyticsListener;

    @Autowired
    private UrlRepository urlRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AnalyticsEventRepository analyticsEventRepository;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        analyticsEventRepository.deleteAll();
        urlRepository.deleteAll();
        userRepository.deleteAll();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
    }

    @Test
    void updateUrlInvalidatesOldCacheAndServesUpdatedRedirect() {
        createUser("owner");
        UrlResponse created = urlService.createUrl(buildRequest("https://example.com/original", "portfolio"), "owner");

        UrlCacheDto cachedBeforeUpdate = redirectService.getUrlForRedirect(created.getShortCode());
        assertEquals("https://example.com/original", cachedBeforeUpdate.getLongUrl());
        assertNotNull(redisTemplate.opsForValue().get(cacheKey(created.getShortCode())));

        UrlRequest updateRequest = buildRequest("https://example.com/updated", "resume");
        UrlResponse updated = urlService.updateUrl(created.getId(), updateRequest, "owner");

        assertNull(redisTemplate.opsForValue().get(cacheKey("portfolio")));
        assertNull(redisTemplate.opsForValue().get(cacheKey(updated.getShortCode())));

        UrlCacheDto redirect = redirectService.getUrlForRedirect(updated.getShortCode());
        assertEquals("https://example.com/updated", redirect.getLongUrl());
        assertNotNull(redisTemplate.opsForValue().get(cacheKey(updated.getShortCode())));
        assertThrows(IllegalArgumentException.class, () -> redirectService.getUrlForRedirect("portfolio"));
    }

    @Test
    void deleteUrlInvalidatesCacheAndBlocksFutureRedirects() {
        createUser("owner");
        UrlResponse created = urlService.createUrl(buildRequest("https://example.com/delete-me", "remove"), "owner");

        redirectService.getUrlForRedirect(created.getShortCode());
        assertNotNull(redisTemplate.opsForValue().get(cacheKey(created.getShortCode())));

        urlService.deleteUrl(created.getId(), "owner");

        assertNull(redisTemplate.opsForValue().get(cacheKey(created.getShortCode())));
        assertThrows(IllegalArgumentException.class, () -> redirectService.getUrlForRedirect(created.getShortCode()));
    }

    @Test
    void analyticsEventsIncrementClickCountWithoutLosingUpdates() throws InterruptedException {
        Url url = urlRepository.save(Url.builder()
                .longUrl("https://example.com/analytics")
                .shortCode("trackme")
                .isActive(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .clickCount(0L)
                .build());

        int eventCount = 25;
        for (int i = 0; i < eventCount; i++) {
            analyticsListener.handleAnalyticsEvent(new AnalyticsEventDTO(
                    url.getId(),
                    "127.0.0.1",
                    "JUnit",
                    "https://referrer.example"
            ));
        }

        waitForCondition(Duration.ofSeconds(5), () ->
                analyticsEventRepository.countByUrlId(url.getId()) == eventCount
                        && urlRepository.findById(url.getId())
                        .map(saved -> saved.getClickCount() == eventCount)
                        .orElse(false)
        );

        assertEquals(eventCount, analyticsEventRepository.countByUrlId(url.getId()));
        assertEquals(eventCount, urlRepository.findById(url.getId()).orElseThrow().getClickCount());
    }

    private void createUser(String username) {
        User user = User.builder()
                .username(username)
                .email(username + "@example.com")
                .password(passwordEncoder.encode("secret123"))
                .role(Role.USER)
                .build();
        userRepository.save(user);
    }

    private UrlRequest buildRequest(String longUrl, String alias) {
        UrlRequest request = new UrlRequest();
        request.setLongUrl(longUrl);
        request.setCustomAlias(alias);
        return request;
    }

    private String cacheKey(String shortCode) {
        return "url:" + shortCode;
    }

    private void waitForCondition(Duration timeout, CheckedBooleanSupplier supplier) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (supplier.getAsBoolean()) {
                return;
            }
            Thread.sleep(100);
        }
        fail("Condition was not met within " + timeout);
    }

    @FunctionalInterface
    private interface CheckedBooleanSupplier {
        boolean getAsBoolean();
    }
}
