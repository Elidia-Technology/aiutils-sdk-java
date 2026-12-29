package io.aiutils.sdk.errors;

public class AuthenticationException extends AiUtilsException {
    public AuthenticationException(String message) {
        super(message, 401);
    }
}
