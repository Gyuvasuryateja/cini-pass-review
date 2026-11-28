package com.klu;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CinepassApiGatewayApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ReactiveJwtDecoder jwtDecoder;

    @Autowired
    private SecurityWebFilterChain securityWebFilterChain;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        this.webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @Test
    void contextAndSecurityBeansLoad() {
        assertNotNull(jwtDecoder);
        assertNotNull(securityWebFilterChain);
    }

    @Test
    void protectedEndpointRejectsUnauthenticatedRequest() {
        webTestClient.post()
                .uri("/bookings")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void rateLimiterPermitsAndAddsRateLimitHeaders() {
        webTestClient.get()
                .uri("/gateway/rate-limit/test")
                .header("X-Client-Id", "test-client-pass")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-RateLimit-Limit")
                .expectHeader().exists("X-RateLimit-Remaining")
                .expectHeader().valueEquals("X-RateLimit-Limit", "5");
    }

    @Test
    void rateLimiterReturns429WhenLimitExceeded() {
        String testClientId = "rate-limit-burst-client";

        // Consume all 5 available tokens in test bucket
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/gateway/rate-limit/test")
                    .header("X-Client-Id", testClientId)
                    .exchange()
                    .expectStatus().isOk();
        }

        // 6th immediate request must be throttled with HTTP 429 Too Many Requests
        webTestClient.get()
                .uri("/gateway/rate-limit/test")
                .header("X-Client-Id", testClientId)
                .exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("X-RateLimit-Remaining", "0")
                .expectHeader().valueEquals("Retry-After", "1")
                .expectBody()
                .jsonPath("$.status").isEqualTo(429)
                .jsonPath("$.error").isEqualTo("Too Many Requests");
    }
}
