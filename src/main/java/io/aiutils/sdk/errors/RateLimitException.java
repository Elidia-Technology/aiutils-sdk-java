package io.aiutils.sdk.errors;

public class RateLimitException extends AiUtilsException {
    private final String retryAfter;

    public RateLimitException(String message, String retryAfter) {
        super(message, 429);
        this.retryAfter = retryAfter;
    }

    public String getRetryAfter() {
        return retryAfter;
    }
}
