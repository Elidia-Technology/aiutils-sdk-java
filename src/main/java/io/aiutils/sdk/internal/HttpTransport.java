package io.aiutils.sdk.internal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.aiutils.sdk.errors.*;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

public class HttpTransport {
    private static final String API_VERSION = "2026-07-01";
    private static final String SDK_VERSION = "1.0.0";

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String apiKey;
    private final int maxRetries;
    private final Gson gson;

    public HttpTransport(String baseUrl, String apiKey, Duration timeout, int maxRetries) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.maxRetries = maxRetries;
        this.gson = new Gson();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
    }

    public Gson gson() {
        return gson;
    }

    public <T> T request(String method, String path, Object body, Class<T> responseType) {
        String responseBody = executeWithRetry(method, path, body);
        if (responseType == null || responseType == Void.class) {
            return null;
        }
        return gson.fromJson(responseBody, responseType);
    }

    public String requestRaw(String method, String path, Object body) {
        return executeWithRetry(method, path, body);
    }

    public byte[] requestBytes(String method, String path) {
        HttpRequest req = buildRequest(method, path, null);
        try {
            HttpResponse<byte[]> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return resp.body();
            }
            String detail = extractErrorDetail(new String(resp.body(), StandardCharsets.UTF_8));
            String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
            throw classifyError(resp.statusCode(), detail, retryAfter);
        } catch (AiUtilsException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("Request failed: " + e.getMessage(), 0);
        }
    }

    public InputStream requestStream(String method, String path, Object body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + apiKey)
                .header("API-Version", API_VERSION)
                .header("User-Agent", "aiutils-java/" + SDK_VERSION)
                .header("Accept", "text/event-stream");

        if (body != null) {
            String json = gson.toJson(body);
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        try {
            HttpResponse<InputStream> resp = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return resp.body();
            }
            byte[] errorBody = resp.body().readAllBytes();
            String detail = extractErrorDetail(new String(errorBody, StandardCharsets.UTF_8));
            String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
            throw classifyError(resp.statusCode(), detail, retryAfter);
        } catch (AiUtilsException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("Stream request failed: " + e.getMessage(), 0);
        }
    }

    public HttpResponse<InputStream> requestMultipart(String path, HttpRequest.BodyPublisher bodyPublisher,
                                                       String contentType) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + apiKey)
                .header("API-Version", API_VERSION)
                .header("User-Agent", "aiutils-java/" + SDK_VERSION)
                .header("Content-Type", contentType)
                .POST(bodyPublisher)
                .build();

        try {
            HttpResponse<InputStream> resp = httpClient.send(req,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return resp;
            }
            byte[] errorBody = resp.body().readAllBytes();
            String detail = extractErrorDetail(new String(errorBody, StandardCharsets.UTF_8));
            String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
            throw classifyError(resp.statusCode(), detail, retryAfter);
        } catch (AiUtilsException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("Multipart request failed: " + e.getMessage(), 0);
        }
    }

    private String executeWithRetry(String method, String path, Object body) {
        AiUtilsException lastError = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            if (attempt > 0) {
                long backoffMs = (long) (Math.pow(2, attempt - 1) * 1000);
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ApiException("Request interrupted", 0);
                }
            }

            HttpRequest req = buildRequest(method, path, body);
            try {
                HttpResponse<String> resp = httpClient.send(req,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    return resp.body();
                }

                String detail = extractErrorDetail(resp.body());
                String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
                lastError = classifyError(resp.statusCode(), detail, retryAfter);

                if ((resp.statusCode() == 429 || resp.statusCode() >= 500) && attempt < maxRetries) {
                    if (retryAfter != null) {
                        try {
                            long secs = Long.parseLong(retryAfter);
                            Thread.sleep(secs * 1000);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    continue;
                }

                throw lastError;

            } catch (AiUtilsException e) {
                throw e;
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                lastError = new ApiException("Request failed: " + e.getMessage(), 0);
                if (attempt < maxRetries) {
                    continue;
                }
            }
        }

        throw lastError != null ? lastError : new ApiException("Request failed after retries", 0);
    }

    private HttpRequest buildRequest(String method, String path, Object body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + apiKey)
                .header("API-Version", API_VERSION)
                .header("User-Agent", "aiutils-java/" + SDK_VERSION);

        if (body != null) {
            String json = gson.toJson(body);
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        return builder.build();
    }

    private String extractErrorDetail(String body) {
        try {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            if (obj.has("error") && obj.get("error").isJsonObject()) {
                JsonObject error = obj.getAsJsonObject("error");
                if (error.has("message")) {
                    return error.get("message").getAsString();
                }
            }
            if (obj.has("detail")) {
                return obj.get("detail").getAsString();
            }
        } catch (Exception ignored) {
        }
        if (body == null || body.isEmpty()) {
            return "unknown error";
        }
        return body.length() > 500 ? body.substring(0, 500) : body;
    }

    private AiUtilsException classifyError(int statusCode, String detail, String retryAfter) {
        switch (statusCode) {
            case 401: return new AuthenticationException(detail);
            case 402: return new InsufficientDTException(detail);
            case 403: return new ForbiddenException(detail);
            case 429: return new RateLimitException(detail, retryAfter);
            case 502:
            case 503: return new ProviderException(detail, statusCode);
            default:  return new ApiException(detail, statusCode);
        }
    }
}
