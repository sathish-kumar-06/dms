package com.dms.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Global filter — runs for EVERY request before routing.
 *
 * Responsibilities:
 *   1. Generate a unique X-Trace-Id if not already present
 *   2. Inject it into the forwarded request (so all services log the same traceId)
 *   3. Log method + path + status + latency at the gateway level
 */
@Component
@Slf4j
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    @Override
    public int getOrder() {
        return -100; // Run before routing filters
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // Generate or propagate trace ID
        String traceId = request.getHeaders().getFirst("X-Trace-Id");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        }

        final String finalTraceId = traceId;
        final long startMs = System.currentTimeMillis();

        // Inject trace ID into forwarded request
        ServerHttpRequest mutated = request.mutate()
                .header("X-Trace-Id", finalTraceId)
                .build();

        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(mutated)
                .build();

        // Add trace ID to the response so clients can correlate logs
        mutatedExchange.getResponse().getHeaders().add("X-Trace-Id", finalTraceId);

        return chain.filter(mutatedExchange).then(Mono.fromRunnable(() -> {
            long latency = System.currentTimeMillis() - startMs;
            int status = mutatedExchange.getResponse().getStatusCode() != null
                    ? mutatedExchange.getResponse().getStatusCode().value() : 0;

            log.info("[{}] {} {} → {} ({}ms)",
                    finalTraceId,
                    request.getMethod(),
                    request.getURI().getPath(),
                    status,
                    latency);
        }));
    }
}
