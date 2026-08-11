package com.urlshortener.integration;

import com.urlshortener.dto.UrlResponse;
import com.urlshortener.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EndToEndWorkflowApiTest extends ApiTestSupport {

    @Test
    void shouldCompleteRegisterLoginCreateRedirectAndAnalyticsWorkflow() {
        String username = uniqueValue("workflow");
        String email = username + "@example.com";
        String password = "secret123";

        registerUser(username, email, password)
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .body("username", equalTo(username));

        String token = loginUser(username, password)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getString("token");

        UrlResponse created = createUrlForToken(token, java.util.Map.of(
                "longUrl", "https://example.com/" + uniqueValue("workflow-target"),
                "customAlias", uniqueValue("workflow")
        ));

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .get("/api/urls")
                .then()
                .statusCode(200)
                .body("$", hasSize(1))
                .body("[0].id", equalTo(created.getId().toString()));

        jsonRequest()
                .redirects().follow(false)
                .get("/{shortCode}", created.getShortCode())
                .then()
                .statusCode(302)
                .header("Location", equalTo(created.getLongUrl()));

        waitForCondition(
                Duration.ofSeconds(5),
                () -> analyticsEventRepository.countByUrlId(created.getId()) >= 1,
                "Expected redirect analytics event to be persisted for workflow test"
        );

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .get("/api/analytics/{urlId}", created.getId())
                .then()
                .statusCode(200)
                .body("totalClicks", greaterThanOrEqualTo(1))
                .body("clicksToday", greaterThanOrEqualTo(1));
    }
}
