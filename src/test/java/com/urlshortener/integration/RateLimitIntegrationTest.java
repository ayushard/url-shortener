package com.urlshortener.integration;

import com.urlshortener.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import java.util.Map;

import static org.hamcrest.Matchers.equalTo;

@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class RateLimitIntegrationTest extends ApiTestSupport {

    @Test
    void shouldRejectRequestAfterRateLimitIsExceeded() {
        String token = registerAndGetToken();
        int allowedRequests = rateLimitProperties.capacity();

        for (int i = 0; i < allowedRequests; i++) {
            jsonRequest()
                    .header("Authorization", "Bearer " + token)
                    .body(Map.of(
                            "longUrl", "https://example.com/" + uniqueValue("rate"),
                            "customAlias", uniqueValue("rate")
                    ))
                    .post("/api/urls")
                    .then()
                    .statusCode(200);
        }

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .body(Map.of(
                        "longUrl", "https://example.com/" + uniqueValue("rate-limit"),
                        "customAlias", uniqueValue("rate-limit")
                ))
                .post("/api/urls")
                .then()
                .statusCode(429)
                .body(equalTo("Too many requests. Please try again later."));
    }
}
