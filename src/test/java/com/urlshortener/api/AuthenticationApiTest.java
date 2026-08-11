package com.urlshortener.api;

import com.urlshortener.support.ApiTestSupport;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthenticationApiTest extends ApiTestSupport {

    @Test
    void shouldRegisterUserAndReturnJwtToken() {
        String username = uniqueValue("register");
        String email = username + "@example.com";

        registerUser(username, email, "secret123")
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .body("type", equalTo("Bearer"))
                .body("username", equalTo(username))
                .body("email", equalTo(email));
    }

    @Test
    void shouldRejectDuplicateUsernameRegistration() {
        String username = uniqueValue("duplicate");
        registerUser(username, username + "@example.com", "secret123").then().statusCode(200);

        registerUser(username, uniqueValue("email") + "@example.com", "secret123")
                .then()
                .statusCode(400)
                .body(equalTo("Username is already taken!"));
    }

    @Test
    void shouldRejectRegistrationWithInvalidEmail() {
        jsonRequest()
                .body("""
                        {
                          "username": "%s",
                          "email": "not-an-email",
                          "password": "secret123"
                        }
                        """.formatted(uniqueValue("invalid-email")))
                .post("/api/auth/register")
                .then()
                .statusCode(400)
                .body("email", containsString("well-formed"));
    }

    @Test
    void shouldLoginWithValidCredentials() {
        String username = uniqueValue("login");
        String email = username + "@example.com";
        String password = "secret123";

        registerUser(username, email, password).then().statusCode(200);

        loginUser(username, password)
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .body("username", equalTo(username))
                .body("email", equalTo(email));
    }

    @Test
    void shouldReturnInternalServerErrorForInvalidLoginCredentialsWithCurrentHandler() {
        String username = uniqueValue("bad-login");
        String password = "secret123";

        registerUser(username, username + "@example.com", password).then().statusCode(200);

        loginUser(username, "wrong-password")
                .then()
                .statusCode(500)
                .body(containsString("An internal error occurred"));
    }

    @Test
    void shouldAllowAuthenticatedAccessToProtectedEndpoint() {
        String token = registerAndGetToken();

        jsonRequest()
                .header("Authorization", "Bearer " + token)
                .get("/api/urls")
                .then()
                .statusCode(200);
    }

    @Test
    void shouldRejectProtectedEndpointWithoutAuthentication() {
        jsonRequest()
                .get("/api/urls")
                .then()
                .statusCode(401);
    }

    @Test
    void shouldReturnInternalServerErrorForMalformedJwtWithCurrentFilterBehavior() {
        jsonRequest()
                .header("Authorization", "Bearer not-a-real-jwt")
                .get("/api/urls")
                .then()
                .statusCode(500)
                .body(containsString("An internal error occurred"));
    }

    @Test
    void shouldReturnInternalServerErrorForExpiredJwtWithCurrentFilterBehavior() {
        AuthSession session = registerAndLoginSession();
        String expiredToken = buildExpiredJwt(session.username());

        jsonRequest()
                .header("Authorization", "Bearer " + expiredToken)
                .get("/api/urls")
                .then()
                .statusCode(500)
                .body(containsString("An internal error occurred"));
    }
}
