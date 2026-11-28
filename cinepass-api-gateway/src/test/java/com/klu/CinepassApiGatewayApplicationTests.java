package com.klu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CinepassApiGatewayApplicationTests {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ReactiveJwtDecoder jwtDecoder;

    @Autowired
    private SecurityWebFilterChain securityWebFilterChain;

    @Test
    void contextAndSecurityBeansLoad() {
        assertNotNull(jwtDecoder);
        assertNotNull(securityWebFilterChain);
    }

    @Test
    void protectedEndpointRejectsUnauthenticatedRequest() {
        WebTestClient client = WebTestClient.bindToApplicationContext(context).build();
        client.post()
                .uri("/bookings")
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
