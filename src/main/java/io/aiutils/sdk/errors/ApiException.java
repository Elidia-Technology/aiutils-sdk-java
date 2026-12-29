package io.aiutils.sdk.errors;

public class ApiException extends AiUtilsException {
    public ApiException(String message, int statusCode) {
        super(message, statusCode);
    }
}
