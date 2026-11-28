package com.klu.filter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

/**
 * Enterprise Token Bucket Rate Limiting WebFilter for API Gateway.
 * Intercepts incoming HTTP requests at the gateway edge, enforces per-client
 * request quotas, attaches rate limit telemetry headers (X-RateLimit-*),
 * and throttles excessive traffic with HTTP 429 Too Many Requests.
 */
@Component
public class RateLimitingFilter implements WebFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitingFilter.class);

    private final boolean enabled;
    private final int capacity;
    private final double refillRatePerSecond;

    // Per-client in-memory token buckets
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public RateLimitingFilter(
            @Value("${gateway.rate-limit.enabled:true}") boolean enabled,
            @Value("${gateway.rate-limit.capacity:15}") int capacity,
            @Value("${gateway.rate-limit.refill-rate:3.0}") double refillRatePerSecond) {
        this.enabled = enabled;
        this.capacity = capacity;
        this.refillRatePerSecond = refillRatePerSecond;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }

        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // Bypass swagger & actuator endpoints
        if (path.startsWith("/actuator") || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs")) {
            return chain.filter(exchange);
        }

        String clientKey = resolveClientKey(request);
        TokenBucket bucket = buckets.computeIfAbsent(clientKey, k -> new TokenBucket(capacity, refillRatePerSecond));

        if (bucket.tryConsume()) {
            ServerHttpResponse response = exchange.getResponse();
            response.getHeaders().set("X-RateLimit-Limit", String.valueOf(capacity));
            response.getHeaders().set("X-RateLimit-Remaining", String.valueOf(bucket.getAvailableTokens()));
            response.getHeaders().set("X-RateLimit-Replenish-Rate", String.valueOf(refillRatePerSecond));
            return chain.filter(exchange);
        }

        // Limit exceeded: Return HTTP 429 Too Many Requests
        log.warn("Rate limit [{} requests] exceeded for client [{}] on route [{}]", capacity, clientKey, path);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("X-RateLimit-Limit", String.valueOf(capacity));
        response.getHeaders().set("X-RateLimit-Remaining", "0");
        response.getHeaders().set("Retry-After", "1");

        String body = String.format(
                "{\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Rate limit of %d requests exceeded for client [%s]. Please slow down and retry in a few seconds.\",\"client\":\"%s\",\"timestamp\":\"%s\"}",
                capacity, clientKey, clientKey, Instant.now().toString()
        );

        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private String resolveClientKey(ServerHttpRequest request) {
        // Priority 1: Custom Client / API header (useful for load balancers & testing)
        String clientHeader = request.getHeaders().getFirst("X-Client-Id");
        if (clientHeader != null && !clientHeader.isBlank()) {
            return clientHeader.trim();
        }

        // Priority 2: X-Forwarded-For header from AWS ALB or Proxy
        String xForwardedFor = request.getHeaders().getFirst("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }

        // Priority 3: Remote socket address IP
        if (request.getRemoteAddress() != null && request.getRemoteAddress().getAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }

        return "default-client";
    }

    public Map<String, Object> getRateLimiterStats() {
        return Map.of(
                "enabled", enabled,
                "capacity", capacity,
                "refillRatePerSecond", refillRatePerSecond,
                "activeClientBuckets", buckets.size()
        );
    }

    @Override
    public int getOrder() {
        // High precedence so rate limiting evaluates before downstream authentication
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }

    /**
     * Thread-safe Token Bucket implementation
     */
    public static class TokenBucket {
        private final int capacity;
        private final double refillRatePerMs;
        private double availableTokens;
        private long lastRefillTimestamp;

        public TokenBucket(int capacity, double refillRatePerSecond) {
            this.capacity = capacity;
            this.refillRatePerMs = refillRatePerSecond / 1000.0;
            this.availableTokens = capacity;
            this.lastRefillTimestamp = System.currentTimeMillis();
        }

        public synchronized boolean tryConsume() {
            refill();
            if (availableTokens >= 1.0) {
                availableTokens -= 1.0;
                return true;
            }
            return false;
        }

        public synchronized long getAvailableTokens() {
            refill();
            return (long) Math.floor(availableTokens);
        }

        private void refill() {
            long now = System.currentTimeMillis();
            long elapsed = now - lastRefillTimestamp;
            if (elapsed > 0) {
                double tokensToAdd = elapsed * refillRatePerMs;
                availableTokens = Math.min(capacity, availableTokens + tokensToAdd);
                lastRefillTimestamp = now;
            }
        }
    }
}
