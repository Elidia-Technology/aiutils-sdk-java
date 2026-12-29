package io.aiutils.sdk.errors;

public class AiUtilsException extends RuntimeException {
    private final int statusCode;

    public AiUtilsException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
