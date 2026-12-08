package com.example.media;

public record ServiceConfig(String apiKey, String baseUrl) {
    public static ServiceConfig fromEnvironment() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("INFRAI_API_KEY is required");
        }
        String baseUrl="https://api.infrai.cc/v1";
        return new ServiceConfig(key, baseUrl);
    }
}
