package com.dms.oms.client;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.Map;

@Component
@Slf4j
public class OmsHttpClient {

    private final WebClient webClient;

    @Value("${oms.api-key}")
    private String omsApiKey;

    @Value("${oms.timeout-seconds}")
    private int timeoutSeconds;

    public OmsHttpClient(WebClient.Builder webClientBuilder,
                         @Value("${oms.base-url}") String omsBaseUrl) {
        this.webClient = webClientBuilder
                .baseUrl(omsBaseUrl)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * POSTs the status callback payload to OMS synchronously (blocking call).
     * Returns a result object with the HTTP status and response body.
     */
    public CallbackResult sendCallback(String callbackUrl, Map<String, Object> payload) {
        try {
            String responseBody = webClient
                    .post()
                    .uri(callbackUrl)
                    .header("X-Api-Key", omsApiKey)
                    .header("X-Source", "dms-oms-bridge")
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .block();

            return CallbackResult.success(HttpStatus.OK.value(), responseBody);

        } catch (WebClientResponseException e) {
            log.warn("OMS callback HTTP error: status={}, body={}",
                    e.getStatusCode().value(), e.getResponseBodyAsString());
            return CallbackResult.failure(e.getStatusCode().value(), e.getResponseBodyAsString());

        } catch (Exception e) {
            log.error("OMS callback connection error: {}", e.getMessage());
            return CallbackResult.failure(0, e.getMessage());
        }
    }

    // ── Result DTO ────────────────────────────────────────────────

    @Data
    @AllArgsConstructor(staticName = "of")
    public static class CallbackResult {
        private boolean success;
        private int statusCode;
        private String body;

        public static CallbackResult success(int statusCode, String body) {
            return CallbackResult.of(
                    statusCode >= 200 && statusCode < 300, statusCode, body);
        }

        public static CallbackResult failure(int statusCode, String body) {
            return CallbackResult.of(false, statusCode, body);
        }
    }
}
