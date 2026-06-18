package com.urlshortener;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlShortenerIntegrationTest extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
        // Just verify context starts with Postgres and Redis
        assertTrue(true);
    }
}
