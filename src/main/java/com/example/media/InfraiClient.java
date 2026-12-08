package com.example.media;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public final class InfraiClient {
    private final ServiceConfig config;
    private final HttpClient http;

    public InfraiClient(ServiceConfig config) {
        this.config = config;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public String post(String path, String json, String idempotencyKey) throws IOException, InterruptedException {
        return request("POST", path, json, Map.of("Idempotency-Key", idempotencyKey));
    }

    public String put(String path, String json, String idempotencyKey) throws IOException, InterruptedException {
        return request("PUT", path, json, Map.of("Idempotency-Key", idempotencyKey));
    }

    private String request(String method, String path, String json, Map<String, String> extra)
            throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(config.baseUrl() + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + config.apiKey())
                    .header("Content-Type", "application/json");
            extra.forEach(builder::header);
            HttpRequest request = builder.method(method, HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (envelope.contains("\"ok\":false")) {
                throw new IllegalStateException("Infrai request rejected: " + envelope);
            }
            if (response.statusCode() == 429 && attempt < 2) {
                long retryAfter = response.headers().firstValue("Retry-After").map(Long::parseLong).orElse(1L);
                Thread.sleep(Math.min(retryAfter * 1000L, 8000L) * (1L << attempt));
                continue;
            }
            if (response.statusCode() >= 500) {
                throw new IOException("Infrai transport response: " + response.statusCode());
            }
            return envelope;
        }
        throw new IOException("request retry budget exhausted");
    }

    public static String value(String envelope, String field) {
        String marker = "\"" + field + "\":";
        int start = envelope.indexOf(marker);
        if (start < 0) return "";
        start += marker.length();
        if (envelope.charAt(start) == '"') {
            int end = envelope.indexOf('"', start + 1);
            return end < 0 ? "" : envelope.substring(start + 1, end);
        }
        int end = envelope.indexOf(',', start);
        return envelope.substring(start, end < 0 ? envelope.length() : end).replace("}", "").trim();
    }
}
