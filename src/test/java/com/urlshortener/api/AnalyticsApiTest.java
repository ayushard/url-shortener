package com.urlshortener.api;

import com.urlshortener.dto.UrlResponse;
import com.urlshortener.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AnalyticsApiTest extends ApiTestSupport {

    @Test
    void shouldReturnAnalyticsForOwnedUrlAfterRedirects() {
        AuthSession session = registerAndLoginSession();
        UrlResponse created = createUrlForSession(session,
                "https://example.com/" + uniqueValue("analytics"),
                uniqueValue("analytics"));

        jsonRequest().redirects().follow(false).get("/{shortCode}", created.getShortCode()).then().statusCode(302);
        jsonRequest().redirects().follow(false).get("/{shortCode}", created.getShortCode()).then().statusCode(302);

        waitForCondition(
                Duration.ofSeconds(5),
                () -> analyticsEventRepository.countByUrlId(created.getId()) >= 2,
                "Expected analytics events to be persisted for redirected URL"
        );

        jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .get("/api/analytics/{urlId}", created.getId())
                .then()
                .statusCode(200)
                .body("totalClicks", greaterThanOrEqualTo(2))
                .body("clicksToday", greaterThanOrEqualTo(2));
    }

    @Test
    void shouldRejectAnalyticsRequestForNonExistentUrl() {
        String token = registerAndGetToken();

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .get("/api/analytics/{urlId}", java.util.UUID.randomUUID())
                .then()
                .statusCode(400)
                .body(equalTo("URL not found"));
    }

    @Test
    void shouldRejectAnalyticsRequestForDifferentUsersUrl() {
        AuthSession owner = registerAndLoginSession();
        AuthSession otherUser = registerAndLoginSession();
        UrlResponse created = createUrlForSession(owner,
                "https://example.com/" + uniqueValue("owner-analytics"),
                uniqueValue("owner-analytics"));

        jsonRequest()
                .header("Authorization", "Bearer " + otherUser.token())
                .get("/api/analytics/{urlId}", created.getId())
                .then()
                .statusCode(400)
                .body(equalTo("Unauthorized access to analytics"));
    }

    @Test
    void shouldReturnTopUrlsForAuthenticatedUser() {
        AuthSession session = registerAndLoginSession();
        UrlResponse first = createUrlForSession(session,
                "https://example.com/" + uniqueValue("top-1"),
                uniqueValue("top-1"));
        UrlResponse second = createUrlForSession(session,
                "https://example.com/" + uniqueValue("top-2"),
                uniqueValue("top-2"));

        jsonRequest().redirects().follow(false).get("/{shortCode}", second.getShortCode()).then().statusCode(302);
        jsonRequest().redirects().follow(false).get("/{shortCode}", second.getShortCode()).then().statusCode(302);
        jsonRequest().redirects().follow(false).get("/{shortCode}", first.getShortCode()).then().statusCode(302);

        waitForCondition(
                Duration.ofSeconds(5),
                () -> urlRepository.findById(second.getId()).map(url -> url.getClickCount() >= 2).orElse(false),
                "Expected top URL click counts to be updated asynchronously"
        );

        jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .get("/api/analytics/top")
                .then()
                .statusCode(200)
                .body("$", hasSize(2))
                .body("[0].shortCode", equalTo(second.getShortCode()))
                .body("[0].clickCount", greaterThanOrEqualTo(2))
                .body("[1].shortCode", equalTo(first.getShortCode()));
    }
}
