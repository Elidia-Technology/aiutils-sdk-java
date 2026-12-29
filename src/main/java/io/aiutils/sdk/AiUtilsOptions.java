package io.aiutils.sdk;

import java.time.Duration;

public class AiUtilsOptions {
    private String baseUrl = "https://developer-api.aiutils.io";
    private Duration timeout = Duration.ofSeconds(60);
    private int maxRetries = 2;

    public AiUtilsOptions baseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
        return this;
    }

    public AiUtilsOptions timeout(Duration timeout) {
        this.timeout = timeout;
        return this;
    }

    public AiUtilsOptions maxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
        return this;
    }

    public String getBaseUrl() { return baseUrl; }
    public Duration getTimeout() { return timeout; }
    public int getMaxRetries() { return maxRetries; }
}
