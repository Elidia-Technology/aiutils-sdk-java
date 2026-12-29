package io.aiutils.sdk.errors;

public class ForbiddenException extends AiUtilsException {
    public ForbiddenException(String message) {
        super(message, 403);
    }
}
