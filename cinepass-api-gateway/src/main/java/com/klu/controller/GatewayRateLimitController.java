package com.klu.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.klu.filter.RateLimitingFilter;

@RestController
@RequestMapping("/gateway")
public class GatewayRateLimitController {

    private final RateLimitingFilter rateLimitingFilter;

    public GatewayRateLimitController(RateLimitingFilter rateLimitingFilter) {
        this.rateLimitingFilter = rateLimitingFilter;
    }

    @GetMapping("/rate-limit/status")
    public ResponseEntity<Map<String, Object>> getRateLimitStatus() {
        return ResponseEntity.ok(Map.of(
                "service", "CINEPASS-API-GATEWAY",
                "status", "UP",
                "rateLimiter", rateLimitingFilter.getRateLimiterStats(),
                "timestamp", Instant.now().toString()
        ));
    }

    @GetMapping("/rate-limit/test")
    public ResponseEntity<Map<String, Object>> testRateLimitEndpoint() {
        return ResponseEntity.ok(Map.of(
                "status", "ALLOWED",
                "message", "Request successfully processed through API Gateway rate limiter.",
                "timestamp", Instant.now().toString()
        ));
    }
}
