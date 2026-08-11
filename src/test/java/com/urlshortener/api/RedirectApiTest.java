package com.urlshortener.api;

import com.urlshortener.dto.UrlResponse;
import com.urlshortener.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RedirectApiTest extends ApiTestSupport {

    @Test
    void shouldRedirectToOriginalUrlForValidShortCode() {
        AuthSession session = registerAndLoginSession();
        String targetUrl = "https://example.com/" + uniqueValue("redirect");
        UrlResponse created = createUrlForSession(session, targetUrl, uniqueValue("go"));

        jsonRequest()
                .redirects().follow(false)
                .get("/{shortCode}", created.getShortCode())
                .then()
                .statusCode(302)
                .header("Location", equalTo(targetUrl));
    }

    @Test
    void shouldReturnGoneForNonExistentShortCode() {
        jsonRequest()
                .redirects().follow(false)
                .get("/{shortCode}", "missing123")
                .then()
                .statusCode(410);
    }

    @Test
    void shouldPopulateRedisCacheAfterFirstRedirect() {
        AuthSession session = registerAndLoginSession();
        UrlResponse created = createUrlForSession(session,
                "https://example.com/" + uniqueValue("cache"),
                uniqueValue("cache"));

        jsonRequest()
                .redirects().follow(false)
                .get("/{shortCode}", created.getShortCode())
                .then()
                .statusCode(302);

        Object cached = redisTemplate.opsForValue().get("url:" + created.getShortCode());
        org.junit.jupiter.api.Assertions.assertNotNull(cached);

        jsonRequest()
                .redirects().follow(false)
                .get("/{shortCode}", created.getShortCode())
                .then()
                .statusCode(302)
                .header("Location", notNullValue());
    }
}
