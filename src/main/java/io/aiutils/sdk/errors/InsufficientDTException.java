package io.aiutils.sdk.errors;

public class InsufficientDTException extends AiUtilsException {
    public InsufficientDTException(String message) {
        super(message, 402);
    }
}
