package com.urlshortener.support;

import com.urlshortener.AbstractIntegrationTest;
import com.urlshortener.config.RateLimitProperties;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.repository.AnalyticsEventRepository;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.RedisTemplate;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.fail;

public abstract class ApiTestSupport extends AbstractIntegrationTest {

    @LocalServerPort
    protected int port;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected UrlRepository urlRepository;

    @Autowired
    protected AnalyticsEventRepository analyticsEventRepository;

    @Autowired
    protected RedisTemplate<String, Object> redisTemplate;

    @Autowired
    protected RateLimitProperties rateLimitProperties;

    @BeforeEach
    void resetApiTestState() {
        analyticsEventRepository.deleteAll();
        urlRepository.deleteAll();
        userRepository.deleteAll();
        if (redisTemplate.getConnectionFactory() != null) {
            redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        }

        RestAssured.baseURI = "http://localhost";
        RestAssured.port = port;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    protected RequestSpecification jsonRequest() {
        return given()
                .baseUri(RestAssured.baseURI)
                .port(port)
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON);
    }

    protected Response registerUser(String username, String email, String password) {
        return jsonRequest()
                .body(Map.of(
                        "username", username,
                        "email", email,
                        "password", password
                ))
                .post("/api/auth/register");
    }

    protected Response loginUser(String username, String password) {
        return jsonRequest()
                .body(Map.of(
                        "username", username,
                        "password", password
                ))
                .post("/api/auth/login");
    }

    protected String registerAndGetToken() {
        String username = uniqueValue("user");
        Response response = registerUser(username, username + "@example.com", "secret123");
        response.then().statusCode(200);
        return response.jsonPath().getString("token");
    }

    protected AuthSession registerAndLoginSession() {
        String username = uniqueValue("user");
        String email = username + "@example.com";
        String password = "secret123";

        registerUser(username, email, password).then().statusCode(200);
        Response loginResponse = loginUser(username, password);
        loginResponse.then().statusCode(200);

        return new AuthSession(
                username,
                email,
                password,
                loginResponse.jsonPath().getString("token")
        );
    }

    protected UrlResponse createUrlForToken(String token, Map<String, Object> payload) {
        return jsonRequest()
                .header("Authorization", "Bearer " + token)
                .body(payload)
                .post("/api/urls")
                .then()
                .statusCode(200)
                .extract()
                .as(UrlResponse.class);
    }

    protected UrlResponse createUrlForSession(AuthSession session, String longUrl, String customAlias) {
        Map<String, Object> payload = customAlias == null
                ? Map.of("longUrl", longUrl)
                : Map.of("longUrl", longUrl, "customAlias", customAlias);
        return createUrlForToken(session.token(), payload);
    }

    protected String uniqueValue(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected String buildExpiredJwt(String username) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_JWT_SECRET));
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(username)
                .issuedAt(new Date(now - Duration.ofHours(2).toMillis()))
                .expiration(new Date(now - Duration.ofHours(1).toMillis()))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    protected void waitForCondition(Duration timeout, CheckedBooleanSupplier supplier, String failureMessage) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (supplier.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                fail("Polling interrupted while waiting for condition");
            }
        }
        fail(failureMessage);
    }

    @FunctionalInterface
    protected interface CheckedBooleanSupplier {
        boolean getAsBoolean();
    }

    protected record AuthSession(String username, String email, String password, String token) {
    }
}
