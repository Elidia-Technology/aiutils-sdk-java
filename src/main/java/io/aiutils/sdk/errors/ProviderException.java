package io.aiutils.sdk.errors;

public class ProviderException extends AiUtilsException {
    public ProviderException(String message, int statusCode) {
        super(message, statusCode);
    }
}
