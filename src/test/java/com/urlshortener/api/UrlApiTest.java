package com.urlshortener.api;

import com.urlshortener.domain.entity.Url;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UrlApiTest extends ApiTestSupport {

    @Test
    void shouldCreateShortUrlForAuthenticatedUser() {
        AuthSession session = registerAndLoginSession();
        String alias = uniqueValue("alias");

        UrlResponse response = jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .body(Map.of(
                        "longUrl", "https://example.com/" + uniqueValue("page"),
                        "customAlias", alias
                ))
                .post("/api/urls")
                .then()
                .statusCode(200)
                .body("id", notNullValue())
                .body("shortCode", equalTo(alias))
                .body("customAlias", equalTo(alias))
                .body("shortUrl", containsString("/" + alias))
                .extract()
                .as(UrlResponse.class);

        Url saved = urlRepository.findById(response.getId()).orElseThrow();
        assertEquals(alias, saved.getShortCode());
        assertEquals(session.username(), saved.getUser().getUsername());
    }

    @Test
    void shouldRejectUrlCreationWithMissingLongUrl() {
        String token = registerAndGetToken();

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .body(Map.of("customAlias", uniqueValue("missing-url")))
                .post("/api/urls")
                .then()
                .statusCode(400)
                .body("longUrl", containsString("must not be blank"));
    }

    @Test
    void shouldRejectUrlCreationWithInvalidLongUrl() {
        String token = registerAndGetToken();

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .body(Map.of(
                        "longUrl", "not-a-url",
                        "customAlias", uniqueValue("invalid-url")
                ))
                .post("/api/urls")
                .then()
                .statusCode(400)
                .body("longUrl", containsString("URL"));
    }

    @Test
    void shouldReturnOnlyUrlsOwnedByAuthenticatedUser() {
        AuthSession owner = registerAndLoginSession();
        AuthSession otherUser = registerAndLoginSession();

        createUrlForSession(owner, "https://example.com/" + uniqueValue("owner"), uniqueValue("owner"));
        createUrlForSession(otherUser, "https://example.com/" + uniqueValue("other"), uniqueValue("other"));

        jsonRequest()
                .header("Authorization", "Bearer " + owner.token())
                .get("/api/urls")
                .then()
                .statusCode(200)
                .body("$", hasSize(1))
                .body("[0].shortCode", containsString("owner"));
    }

    @Test
    void shouldUpdateUrlForOwner() {
        AuthSession session = registerAndLoginSession();
        UrlResponse created = createUrlForSession(session,
                "https://example.com/" + uniqueValue("before"),
                uniqueValue("before"));
        String updatedAlias = uniqueValue("after");

        jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .body(Map.of(
                        "longUrl", "https://example.com/" + uniqueValue("updated"),
                        "customAlias", updatedAlias
                ))
                .put("/api/urls/{id}", created.getId())
                .then()
                .statusCode(200)
                .body("shortCode", equalTo(updatedAlias))
                .body("customAlias", equalTo(updatedAlias))
                .body("longUrl", containsString("updated"));

        Url updated = urlRepository.findById(created.getId()).orElseThrow();
        assertEquals(updatedAlias, updated.getShortCode());
        assertEquals(updatedAlias, updated.getCustomAlias());
    }

    @Test
    void shouldDeleteUrlForOwnerAndRemoveItFromSubsequentListing() {
        AuthSession session = registerAndLoginSession();
        UrlResponse created = createUrlForSession(session,
                "https://example.com/" + uniqueValue("delete"),
                uniqueValue("delete"));

        jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .delete("/api/urls/{id}", created.getId())
                .then()
                .statusCode(200);

        assertFalse(urlRepository.findById(created.getId()).isPresent());

        jsonRequest()
                .header("Authorization", "Bearer " + session.token())
                .get("/api/urls")
                .then()
                .statusCode(200)
                .body("$", hasSize(0));
    }

    @Test
    void shouldRejectDeletingNonExistentUrl() {
        String token = registerAndGetToken();

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .delete("/api/urls/{id}", UUID.randomUUID())
                .then()
                .statusCode(400)
                .body(equalTo("Url not found"));
    }

    @Test
    void shouldRejectDeletingAnotherUsersUrl() {
        AuthSession owner = registerAndLoginSession();
        AuthSession attacker = registerAndLoginSession();
        UrlResponse created = createUrlForSession(owner,
                "https://example.com/" + uniqueValue("owner"),
                uniqueValue("owner"));

        jsonRequest()
                .header("Authorization", "Bearer " + attacker.token())
                .delete("/api/urls/{id}", created.getId())
                .then()
                .statusCode(400)
                .body(equalTo("Not authorized to modify this URL"));

        assertTrue(urlRepository.findById(created.getId()).isPresent());
    }
}
