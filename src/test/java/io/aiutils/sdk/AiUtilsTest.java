package io.aiutils.sdk;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import io.aiutils.sdk.errors.ApiException;
import io.aiutils.sdk.errors.AuthenticationException;
import io.aiutils.sdk.errors.ForbiddenException;
import io.aiutils.sdk.errors.InsufficientDTException;
import io.aiutils.sdk.errors.ProviderException;
import io.aiutils.sdk.errors.RateLimitException;
import io.aiutils.sdk.internal.SseParser;

import io.aiutils.sdk.models.AccountModels.*;
import io.aiutils.sdk.models.AudioModels.*;
import io.aiutils.sdk.models.BatchModels.*;
import io.aiutils.sdk.models.BillingModels.*;
import io.aiutils.sdk.models.ChatModels.*;
import io.aiutils.sdk.models.EmbeddingModels.*;
import io.aiutils.sdk.models.FileModels.*;
import io.aiutils.sdk.models.GenerationModels.*;
import io.aiutils.sdk.models.ImageModels.*;
import io.aiutils.sdk.models.ModelModels.*;
import io.aiutils.sdk.models.RagModels.*;
import io.aiutils.sdk.models.ReferralModels.*;
import io.aiutils.sdk.models.TeamModels.*;
import io.aiutils.sdk.models.ToolModels.*;
import io.aiutils.sdk.models.UsageModels.*;
import io.aiutils.sdk.models.VaultModels.*;
import io.aiutils.sdk.models.WalletModels.*;
import io.aiutils.sdk.models.WebhookModels.*;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Comprehensive JUnit 5 test suite for the AiUtils Java SDK.
 *
 * <p>Uses {@link com.sun.net.httpserver.HttpServer} as a lightweight stand-in for the
 * AiUtils Developer API - no mocking frameworks are used. Each test registers a handler
 * (via {@link #setHandler(HttpHandler)}) that plays the role of the server for that single
 * test, then invokes the SDK method under test and asserts on the result.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AiUtilsTest {

    private static final Gson GSON = new Gson();
    private static final String API_KEY = "test-api-key";

    private HttpServer server;
    private AiUtils client;
    private int port;
    private final AtomicReference<HttpHandler> handlerRef = new AtomicReference<>();

    @BeforeAll
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            HttpHandler handler = handlerRef.get();
            if (handler == null) {
                exchange.sendResponseHeaders(500, -1);
                exchange.close();
                return;
            }
            handler.handle(exchange);
        });
        server.setExecutor(null);
        server.start();
        port = server.getAddress().getPort();

        client = new AiUtils(API_KEY, new AiUtilsOptions()
                .baseUrl("http://localhost:" + port)
                .timeout(Duration.ofSeconds(5))
                .maxRetries(0));
    }

    @AfterAll
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
        if (client != null) {
            client.close();
        }
    }

    @BeforeEach
    void resetHandler() {
        handlerRef.set(null);
    }

    // ------------------------------------------------------------------
    // Test helpers
    // ------------------------------------------------------------------

    private void setHandler(HttpHandler handler) {
        handlerRef.set(handler);
    }

    private void respondJson(HttpExchange ex, int status, Object payload) throws IOException {
        String json = GSON.toJson(payload);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void respondRawJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void respondEmpty(HttpExchange ex, int status) throws IOException {
        ex.sendResponseHeaders(status, -1);
        ex.close();
    }

    private void respondErrorMessage(HttpExchange ex, int status, String message, String retryAfter)
            throws IOException {
        JsonObject inner = new JsonObject();
        inner.addProperty("message", message);
        JsonObject root = new JsonObject();
        root.add("error", inner);
        if (retryAfter != null) {
            ex.getResponseHeaders().add("Retry-After", retryAfter);
        }
        respondRawJson(ex, status, root.toString());
    }

    private void respondErrorDetail(HttpExchange ex, int status, String detail) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("detail", detail);
        respondRawJson(ex, status, root.toString());
    }

    private void respondSse(HttpExchange ex, List<String> dataPayloads) throws IOException {
        ex.getResponseHeaders().add("Content-Type", "text/event-stream");
        ex.sendResponseHeaders(200, 0);
        try (OutputStream os = ex.getResponseBody()) {
            for (String payload : dataPayloads) {
                os.write(("data: " + payload + "\n\n").getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            os.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
        }
    }

    private String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private JsonObject readBodyAsJson(HttpExchange ex) throws IOException {
        return JsonParser.parseString(readBody(ex)).getAsJsonObject();
    }

    // ------------------------------------------------------------------
    // Client initialization
    // ------------------------------------------------------------------

    @Test
    void testAiUtilsOptionsDefaultConfig() {
        AiUtilsOptions options = new AiUtilsOptions();
        assertEquals("https://developer-api.aiutils.io", options.getBaseUrl());
        assertEquals(Duration.ofSeconds(60), options.getTimeout());
        assertEquals(2, options.getMaxRetries());
    }

    @Test
    void testAiUtilsOptionsCustomConfig() {
        AiUtilsOptions options = new AiUtilsOptions()
                .baseUrl("https://custom.example.com")
                .timeout(Duration.ofSeconds(15))
                .maxRetries(7);
        assertEquals("https://custom.example.com", options.getBaseUrl());
        assertEquals(Duration.ofSeconds(15), options.getTimeout());
        assertEquals(7, options.getMaxRetries());
    }

    @Test
    void testAiUtilsConstructorWithDefaultOptions() {
        try (AiUtils c = new AiUtils("some-key")) {
            assertNotNull(c.chat);
            assertNotNull(c.wallet);
        }
    }

    @Test
    void testAiUtilsStaticFactoryMethods() {
        try (AiUtils c1 = AiUtils.of("key-1")) {
            assertNotNull(c1.chat);
        }
        try (AiUtils c2 = AiUtils.of("key-2", new AiUtilsOptions().maxRetries(0))) {
            assertNotNull(c2.wallet);
        }
    }

    @Test
    void testAllNamespacesNonNull() {
        assertNotNull(client.chat);
        assertNotNull(client.images);
        assertNotNull(client.embeddings);
        assertNotNull(client.generations);
        assertNotNull(client.models);
        assertNotNull(client.wallet);
        assertNotNull(client.billing);
        assertNotNull(client.webhooks);
        assertNotNull(client.files);
        assertNotNull(client.tools);
        assertNotNull(client.batch);
        assertNotNull(client.teams);
        assertNotNull(client.usage);
        assertNotNull(client.referrals);
        assertNotNull(client.account);
        assertNotNull(client.vault);
        assertNotNull(client.rag);
        assertNotNull(client.audio);
        assertNotNull(client.account());
        assertNotNull(client.vault());
        assertNotNull(client.rag());
    }

    @Test
    void testAuthorizationHeaderIsSentOnEveryRequest() throws IOException {
        AtomicReference<String> capturedAuth = new AtomicReference<>();
        setHandler(ex -> {
            capturedAuth.set(ex.getRequestHeaders().getFirst("Authorization"));
            respondJson(ex, 200, new WalletBalance());
        });
        client.wallet.balance();
        assertEquals("Bearer " + API_KEY, capturedAuth.get());
    }

    @Test
    void testApiVersionAndUserAgentHeadersAreSent() throws IOException {
        AtomicReference<String> apiVersion = new AtomicReference<>();
        AtomicReference<String> userAgent = new AtomicReference<>();
        setHandler(ex -> {
            apiVersion.set(ex.getRequestHeaders().getFirst("API-Version"));
            userAgent.set(ex.getRequestHeaders().getFirst("User-Agent"));
            respondJson(ex, 200, new WalletBalance());
        });
        client.wallet.balance();
        assertNotNull(apiVersion.get());
        assertTrue(userAgent.get().startsWith("aiutils-java/"));
    }

    // ------------------------------------------------------------------
    // Chat
    // ------------------------------------------------------------------

    @Test
    void testChatCreate() throws IOException {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            ChatResponse resp = new ChatResponse();
            resp.id = "chatcmpl_1";
            resp.object = "chat.completion";
            resp.created = 1700000000L;
            resp.model = "gpt-test";
            resp.provider = "openai";
            ChatUsage usage = new ChatUsage();
            usage.promptTokens = 5;
            usage.completionTokens = 7;
            usage.totalTokens = 12;
            usage.dtConsumed = 0.5;
            resp.usage = usage;
            ChatChoice choice = new ChatChoice();
            choice.index = 0;
            choice.message = new ChatMessage("assistant", "Hello there");
            choice.finishReason = "stop";
            resp.choices = List.of(choice);
            respondJson(ex, 200, resp);
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Hi"));

        ChatResponse resp = client.chat.create(req);
        assertEquals("chatcmpl_1", resp.id);
        assertEquals("openai", resp.provider);
        assertEquals(1, resp.choices.size());
        assertEquals("Hello there", resp.choices.get(0).message.content);
        assertEquals(12, resp.usage.totalTokens);
    }

    @Test
    void testChatCreateRejectsTruthyStreamBeforeAnyRequest() {
        AtomicInteger requestCount = new AtomicInteger(0);
        setHandler(ex -> {
            requestCount.incrementAndGet();
            respondJson(ex, 200, new ChatResponse());
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Hi"));
        req.stream = Boolean.TRUE;

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> client.chat.create(req));
        assertTrue(ex.getMessage().contains("stream"));
        assertEquals(0, requestCount.get(),
                "create(stream=true) must be rejected before any request reaches the server");
    }

    @Test
    void testChatCreateAllowsNullOrFalseStream() throws IOException {
        AtomicInteger requestCount = new AtomicInteger(0);
        setHandler(ex -> {
            requestCount.incrementAndGet();
            ChatResponse resp = new ChatResponse();
            resp.id = "chatcmpl_" + requestCount.get();
            resp.object = "chat.completion";
            resp.model = "gpt-test";
            resp.choices = List.of();
            respondJson(ex, 200, resp);
        });

        ChatRequest nullStream = new ChatRequest();
        nullStream.model = "gpt-test";
        nullStream.messages = List.of(new ChatMessage("user", "Hi"));
        ChatResponse first = client.chat.create(nullStream);
        assertEquals("chatcmpl_1", first.id);

        ChatRequest falseStream = new ChatRequest();
        falseStream.model = "gpt-test";
        falseStream.messages = List.of(new ChatMessage("user", "Hi"));
        falseStream.stream = Boolean.FALSE;
        ChatResponse second = client.chat.create(falseStream);
        assertEquals("chatcmpl_2", second.id);

        assertEquals(2, requestCount.get());
    }

    @Test
    void testChatCreateWithParams() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ChatResponse resp = new ChatResponse();
            resp.id = "chatcmpl_2";
            resp.model = "gpt-test";
            resp.choices = List.of();
            respondJson(ex, 200, resp);
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Explain SDKs"));
        req.temperature = 0.7;
        req.maxTokens = 256;
        req.topP = 0.9;

        client.chat.create(req);

        JsonObject body = capturedBody.get();
        assertEquals(0.7, body.get("temperature").getAsDouble(), 0.0001);
        assertEquals(256, body.get("max_tokens").getAsInt());
        assertEquals(0.9, body.get("top_p").getAsDouble(), 0.0001);
    }

    @Test
    void testChatCreateWithResponseFormat() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ChatResponse resp = new ChatResponse();
            resp.id = "chatcmpl_3";
            resp.model = "gpt-test";
            resp.choices = List.of();
            respondJson(ex, 200, resp);
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Return JSON"));
        req.responseFormat = Map.of("type", "json_object");

        client.chat.create(req);

        JsonObject body = capturedBody.get();
        assertTrue(body.has("response_format"));
        assertEquals("json_object", body.getAsJsonObject("response_format").get("type").getAsString());
    }

    @Test
    void testChatCreateOmitsResponseFormatWhenUnset() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ChatResponse resp = new ChatResponse();
            resp.id = "chatcmpl_4";
            resp.model = "gpt-test";
            resp.choices = List.of();
            respondJson(ex, 200, resp);
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Hi"));
        req.responseFormat = null;

        client.chat.create(req);

        assertFalse(capturedBody.get().has("response_format"));
    }

    @Test
    void testChatStreamSendsResponseFormat() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondSse(ex, List.of("{\"id\":\"chunk1\",\"model\":\"gpt-test\",\"choices\":[]}"));
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Return JSON"));
        req.responseFormat = Map.of("type", "json_object");

        try (var stream = client.chat.stream(req)) {
            // consume the stream
            for (ChatStreamChunk ignored : stream) {
                // no-op
            }
        }

        JsonObject body = capturedBody.get();
        assertEquals("json_object", body.getAsJsonObject("response_format").get("type").getAsString());
    }

    @Test
    void testChatStream() throws IOException {
        setHandler(ex -> {
            ChatStreamChunk c1 = new ChatStreamChunk();
            c1.id = "chunk1";
            c1.model = "gpt-test";
            ChatStreamChoice choice1 = new ChatStreamChoice();
            choice1.index = 0;
            ChatStreamDelta delta1 = new ChatStreamDelta();
            delta1.role = "assistant";
            delta1.content = "Hello";
            choice1.delta = delta1;
            c1.choices = List.of(choice1);

            ChatStreamChunk c2 = new ChatStreamChunk();
            c2.id = "chunk2";
            c2.model = "gpt-test";
            ChatStreamChoice choice2 = new ChatStreamChoice();
            choice2.index = 0;
            ChatStreamDelta delta2 = new ChatStreamDelta();
            delta2.content = " world";
            choice2.delta = delta2;
            choice2.finishReason = "stop";
            c2.choices = List.of(choice2);

            respondSse(ex, List.of(GSON.toJson(c1), GSON.toJson(c2)));
        });

        ChatRequest req = new ChatRequest();
        req.model = "gpt-test";
        req.messages = List.of(new ChatMessage("user", "Hi"));

        StringBuilder collected = new StringBuilder();
        try (var stream = client.chat.stream(req)) {
            for (ChatStreamChunk chunk : stream) {
                collected.append(chunk.choices.get(0).delta.content);
            }
        }
        assertEquals("Hello world", collected.toString());
    }

    // ------------------------------------------------------------------
    // Images
    // ------------------------------------------------------------------

    @Test
    void testImagesGenerate() throws IOException {
        setHandler(ex -> {
            ImageResponse resp = new ImageResponse();
            resp.created = 1700000000L;
            ImageData data = new ImageData();
            data.url = "https://cdn.example.com/img1.png";
            resp.data = List.of(data);
            respondJson(ex, 200, resp);
        });

        ImageRequest req = new ImageRequest();
        req.model = "image-model";
        req.prompt = "a red fox";
        req.n = 1;

        ImageResponse resp = client.images.generate(req);
        assertEquals(1, resp.data.size());
        assertEquals("https://cdn.example.com/img1.png", resp.data.get(0).url);
    }

    @Test
    void testImagesGenerateWithSize() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ImageResponse resp = new ImageResponse();
            resp.created = 1700000001L;
            ImageData d1 = new ImageData();
            d1.url = "https://cdn.example.com/a.png";
            ImageData d2 = new ImageData();
            d2.url = "https://cdn.example.com/b.png";
            resp.data = List.of(d1, d2);
            respondJson(ex, 200, resp);
        });

        ImageRequest req = new ImageRequest();
        req.model = "image-model";
        req.prompt = "a blue whale";
        req.n = 2;
        req.size = "1024x1024";

        ImageResponse resp = client.images.generate(req);
        assertEquals("1024x1024", capturedBody.get().get("size").getAsString());
        assertEquals(2, resp.data.size());
    }

    // ------------------------------------------------------------------
    // Embeddings
    // ------------------------------------------------------------------

    @Test
    void testEmbeddingsCreateSingle() throws IOException {
        setHandler(ex -> {
            EmbeddingResponse resp = new EmbeddingResponse();
            resp.object = "list";
            resp.model = "embed-model";
            EmbeddingData data = new EmbeddingData();
            data.object = "embedding";
            data.index = 0;
            data.embedding = List.of(0.1, 0.2, 0.3);
            resp.data = List.of(data);
            EmbeddingUsage usage = new EmbeddingUsage();
            usage.promptTokens = 3;
            usage.totalTokens = 3;
            resp.usage = usage;
            respondJson(ex, 200, resp);
        });

        EmbeddingRequest req = new EmbeddingRequest();
        req.model = "embed-model";
        req.input = "hello world";

        EmbeddingResponse resp = client.embeddings.create(req);
        assertEquals(1, resp.data.size());
        assertEquals(3, resp.data.get(0).embedding.size());
        assertEquals(3, resp.usage.totalTokens);
    }

    @Test
    void testEmbeddingsCreateArray() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            EmbeddingResponse resp = new EmbeddingResponse();
            resp.object = "list";
            resp.model = "embed-model";
            EmbeddingData d1 = new EmbeddingData();
            d1.index = 0;
            d1.embedding = List.of(0.1, 0.2);
            EmbeddingData d2 = new EmbeddingData();
            d2.index = 1;
            d2.embedding = List.of(0.3, 0.4);
            resp.data = List.of(d1, d2);
            respondJson(ex, 200, resp);
        });

        EmbeddingRequest req = new EmbeddingRequest();
        req.model = "embed-model";
        req.input = List.of("first string", "second string");

        EmbeddingResponse resp = client.embeddings.create(req);
        assertEquals(2, capturedBody.get().getAsJsonArray("input").size());
        assertEquals(2, resp.data.size());
        assertEquals(1, resp.data.get(1).index);
    }

    // ------------------------------------------------------------------
    // Generations
    // ------------------------------------------------------------------

    @Test
    void testGenerationsCreateCompleted() throws IOException {
        setHandler(ex -> {
            GenerationResponse resp = new GenerationResponse();
            resp.id = "gen_1";
            resp.status = "completed";
            resp.model = "gen-model";
            resp.output = Map.of("text", "done");
            respondJson(ex, 200, resp);
        });

        GenerationRequest req = new GenerationRequest();
        req.model = "gen-model";
        req.parameters = Map.of("prompt", "hi");
        req.waitForCompletion = true;
        req.timeout = 5;

        GenerationResponse resp = client.generations.create(req);
        assertEquals("completed", resp.status);
        assertEquals("gen_1", resp.id);
    }

    @Test
    void testGenerationsCreateNoWait() throws IOException {
        setHandler(ex -> {
            GenerationResponse resp = new GenerationResponse();
            resp.id = "gen_2";
            resp.status = "processing";
            resp.model = "gen-model";
            respondJson(ex, 200, resp);
        });

        GenerationRequest req = new GenerationRequest();
        req.model = "gen-model";
        req.waitForCompletion = false;

        GenerationResponse resp = client.generations.create(req);
        assertEquals("processing", resp.status);
    }

    @Test
    void testGenerationsGet() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertTrue(ex.getRequestURI().getPath().endsWith("/gen_42"));
            GenerationResponse resp = new GenerationResponse();
            resp.id = "gen_42";
            resp.status = "completed";
            resp.dtConsumed = 1.25;
            respondJson(ex, 200, resp);
        });

        GenerationResponse resp = client.generations.get("gen_42");
        assertEquals("gen_42", resp.id);
        assertEquals(1.25, resp.dtConsumed, 0.0001);
    }

    @Test
    void testGenerationsStream() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            respondSse(ex, List.of("{\"progress\":50}", "{\"progress\":100}"));
        });

        try (var stream = client.generations.stream("gen_99")) {
            Map<String, Object> e1 = stream.next();
            assertEquals(50.0, (Double) e1.get("progress"));
            Map<String, Object> e2 = stream.next();
            assertEquals(100.0, (Double) e2.get("progress"));
            assertNull(stream.next());
        }
    }

    // ------------------------------------------------------------------
    // Models
    // ------------------------------------------------------------------

    @Test
    void testModelsListWithFilter() throws IOException {
        AtomicReference<String> capturedQuery = new AtomicReference<>();
        setHandler(ex -> {
            capturedQuery.set(ex.getRequestURI().getQuery());
            ModelListResponse resp = new ModelListResponse();
            ModelInfo info = new ModelInfo();
            info.id = "gpt-test";
            info.vendor = "openai";
            info.category = "chat";
            resp.models = List.of(info);
            resp.total = 1;
            resp.page = 1;
            resp.pageSize = 20;
            respondJson(ex, 200, resp);
        });

        ModelListResponse resp = client.models.list("chat", "openai", "gpt", 1, 20);
        assertTrue(capturedQuery.get().contains("category=chat"));
        assertTrue(capturedQuery.get().contains("vendor=openai"));
        assertTrue(capturedQuery.get().contains("search=gpt"));
        assertEquals(1, resp.total);
        assertEquals("gpt-test", resp.models.get(0).id);
    }

    @Test
    void testModelsListNoParams() throws IOException {
        AtomicReference<String> capturedQuery = new AtomicReference<>();
        setHandler(ex -> {
            capturedQuery.set(ex.getRequestURI().getQuery());
            ModelListResponse resp = new ModelListResponse();
            resp.models = List.of();
            resp.total = 0;
            respondJson(ex, 200, resp);
        });

        ModelListResponse resp = client.models.list();
        assertNull(capturedQuery.get());
        assertEquals(0, resp.total);
    }

    @Test
    void testModelsGet() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/gpt-test"));
            ModelDetailResponse resp = new ModelDetailResponse();
            ModelInfo info = new ModelInfo();
            info.id = "gpt-test";
            info.name = "GPT Test";
            resp.model = info;
            resp.inputSchema = Map.of("type", "object");
            respondJson(ex, 200, resp);
        });

        ModelDetailResponse resp = client.models.get("gpt-test");
        assertEquals("GPT Test", resp.model.name);
        assertEquals("object", resp.inputSchema.get("type"));
    }

    @Test
    void testModelsPricing() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            PricingEstimate resp = new PricingEstimate();
            resp.model = "gpt-test";
            resp.estimatedDT = 2.5;
            resp.estimatedUS = 0.05;
            resp.unit = "request";
            respondJson(ex, 200, resp);
        });

        PricingEstimate resp = client.models.pricing("gpt-test", Map.of("tokens", 100));
        assertEquals("gpt-test", capturedBody.get().get("model").getAsString());
        assertEquals(2.5, resp.estimatedDT, 0.0001);
    }

    @Test
    void testModelsGetPricing() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/gpt-test/pricing"));
            ModelCatalogPricing resp = new ModelCatalogPricing();
            resp.modelId = "gpt-test";
            ModelPricing pricing = new ModelPricing();
            pricing.credits = 2.5;
            pricing.unit = "1M tokens";
            pricing.free = false;
            resp.pricing = pricing;
            resp.usdToDt = 300;
            respondJson(ex, 200, resp);
        });

        ModelCatalogPricing resp = client.models.getPricing("gpt-test");
        assertEquals("gpt-test", resp.modelId);
        assertEquals(2.5, resp.pricing.credits, 0.0001);
        assertEquals(300, resp.usdToDt, 0.0001);
    }

    // ------------------------------------------------------------------
    // Wallet
    // ------------------------------------------------------------------

    @Test
    void testWalletBalance() throws IOException {
        setHandler(ex -> {
            WalletBalance balance = new WalletBalance();
            balance.balanceDT = 100.5;
            balance.subscriptionDT = 50;
            balance.paygDT = 50.5;
            balance.dailyDTUsed = 3.0;
            respondJson(ex, 200, balance);
        });

        WalletBalance balance = client.wallet.balance();
        assertEquals(100.5, balance.balanceDT, 0.0001);
        assertEquals(50, balance.subscriptionDT, 0.0001);
    }

    @Test
    void testWalletTransactions() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=5"));
            TransactionList list = new TransactionList();
            Transaction t = new Transaction();
            t.id = "tx_1";
            t.amountDT = 10;
            t.type = "debit";
            t.createdAt = "2026-01-01T00:00:00Z";
            list.transactions = List.of(t);
            list.hasMore = false;
            respondJson(ex, 200, list);
        });

        TransactionList list = client.wallet.transactions(5, null);
        assertEquals(1, list.transactions.size());
        assertFalse(list.hasMore);
    }

    @Test
    void testWalletTransactionsAutoPaginate() throws IOException {
        setHandler(ex -> {
            String query = ex.getRequestURI().getQuery();
            TransactionList page = new TransactionList();
            if (query == null || !query.contains("after=")) {
                Transaction t1 = new Transaction();
                t1.id = "tx_1";
                t1.createdAt = "2026-01-01T00:00:00Z";
                page.transactions = List.of(t1);
                page.hasMore = true;
            } else {
                Transaction t2 = new Transaction();
                t2.id = "tx_2";
                t2.createdAt = "2026-01-02T00:00:00Z";
                page.transactions = List.of(t2);
                page.hasMore = false;
            }
            respondJson(ex, 200, page);
        });

        TransactionList all = client.wallet.transactionsAutoPaginate(1);
        assertEquals(2, all.transactions.size());
        assertFalse(all.hasMore);
        assertEquals("tx_1", all.transactions.get(0).id);
        assertEquals("tx_2", all.transactions.get(1).id);
    }

    @Test
    void testWalletSetAlertThreshold() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{}");
        });

        client.wallet.setAlertThreshold(200);
        assertEquals(200, capturedBody.get().get("threshold_dt").getAsInt());
    }

    @Test
    void testWalletEstimateCost() throws IOException {
        setHandler(ex -> {
            PricingEstimate resp = new PricingEstimate();
            resp.model = "gen-model";
            resp.estimatedDT = 3.3;
            respondJson(ex, 200, resp);
        });

        PricingEstimate resp = client.wallet.estimateCost("gen-model", null);
        assertEquals(3.3, resp.estimatedDT, 0.0001);
    }

    // ------------------------------------------------------------------
    // Billing
    // ------------------------------------------------------------------

    @Test
    void testBillingListPacks() throws IOException {
        setHandler(ex -> {
            PackListResponse resp = new PackListResponse();
            BillingPack pack = new BillingPack();
            pack.slug = "starter";
            pack.name = "Starter Pack";
            pack.dtAmount = 1000;
            pack.totalDT = 1100;
            resp.packs = List.of(pack);
            respondJson(ex, 200, resp);
        });

        List<BillingPack> packs = client.billing.listPacks();
        assertEquals(1, packs.size());
        assertEquals("starter", packs.get(0).slug);
        assertEquals(1100, packs.get(0).totalDT);
    }

    @Test
    void testBillingCheckout() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            CheckoutResponse resp = new CheckoutResponse();
            resp.checkoutUrl = "https://pay.example.com/session/abc";
            resp.orderId = "order_1";
            resp.packSlug = "starter";
            resp.dtAmount = 1000;
            respondJson(ex, 200, resp);
        });

        CheckoutResponse resp = client.billing.checkout("starter");
        assertEquals("starter", capturedBody.get().get("pack_slug").getAsString());
        assertEquals("order_1", resp.orderId);
        assertEquals("https://pay.example.com/session/abc", resp.checkoutUrl);
    }

    @Test
    void testBillingGetInvoice() throws IOException {
        byte[] pdfBytes = "%PDF-1.4 fake invoice contents".getBytes(StandardCharsets.UTF_8);
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/tx_123"));
            ex.getResponseHeaders().add("Content-Type", "application/pdf");
            ex.sendResponseHeaders(200, pdfBytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(pdfBytes);
            }
        });

        byte[] result = client.billing.getInvoice("tx_123");
        assertEquals(pdfBytes.length, result.length);
        assertTrue(new String(result, StandardCharsets.UTF_8).startsWith("%PDF"));
    }

    @Test
    void testBillingReconcileCheckout() throws IOException {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/billing/checkout/reconcile", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"checked\":2,\"completed\":[\"order_1\"],\"dt_credited\":1100}");
        });

        ReconcileResponse resp = client.billing.reconcileCheckout();
        assertEquals(2, resp.checked);
        assertEquals(1100, resp.dtCredited);
        assertEquals(List.of("order_1"), resp.completed);
    }

    // ------------------------------------------------------------------
    // Webhooks
    // ------------------------------------------------------------------

    @Test
    void testWebhooksGetConfig() throws IOException {
        setHandler(ex -> {
            WebhookConfig config = new WebhookConfig();
            config.url = "https://myapp.example.com/hooks";
            config.events = List.of("generation.completed");
            config.isActive = true;
            respondJson(ex, 200, config);
        });

        WebhookConfig config = client.webhooks.getConfig();
        assertTrue(config.isActive);
        assertEquals("https://myapp.example.com/hooks", config.url);
    }

    @Test
    void testWebhooksSetConfig() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            WebhookConfig config = new WebhookConfig();
            config.url = "https://myapp.example.com/hooks";
            config.events = List.of("generation.completed", "generation.failed");
            config.isActive = true;
            respondJson(ex, 200, config);
        });

        SetWebhookRequest req = new SetWebhookRequest();
        req.url = "https://myapp.example.com/hooks";
        req.events = List.of("generation.completed", "generation.failed");
        req.secret = "whsec_123";

        WebhookConfig config = client.webhooks.setConfig(req);
        assertEquals("whsec_123", capturedBody.get().get("secret").getAsString());
        assertEquals(2, config.events.size());
    }

    @Test
    void testWebhooksDeleteConfig() throws IOException {
        AtomicReference<String> capturedMethod = new AtomicReference<>();
        setHandler(ex -> {
            capturedMethod.set(ex.getRequestMethod());
            respondEmpty(ex, 200);
        });

        client.webhooks.deleteConfig();
        assertEquals("DELETE", capturedMethod.get());
    }

    @Test
    void testWebhooksListDeliveries() throws IOException {
        setHandler(ex -> {
            WebhookDeliveryList list = new WebhookDeliveryList();
            WebhookDelivery d = new WebhookDelivery();
            d.id = "del_1";
            d.event = "generation.completed";
            d.status = "delivered";
            d.responseCode = 200;
            list.deliveries = List.of(d);
            list.hasMore = false;
            respondJson(ex, 200, list);
        });

        WebhookDeliveryList list = client.webhooks.listDeliveries(10, null);
        assertEquals(1, list.deliveries.size());
        assertEquals("delivered", list.deliveries.get(0).status);
    }

    @Test
    void testWebhooksListDeliveriesAutoPaginate() throws IOException {
        setHandler(ex -> {
            String query = ex.getRequestURI().getQuery();
            WebhookDeliveryList page = new WebhookDeliveryList();
            if (query == null || !query.contains("after=")) {
                WebhookDelivery d1 = new WebhookDelivery();
                d1.id = "del_1";
                d1.createdAt = "2026-01-01T00:00:00Z";
                page.deliveries = List.of(d1);
                page.hasMore = true;
            } else {
                WebhookDelivery d2 = new WebhookDelivery();
                d2.id = "del_2";
                d2.createdAt = "2026-01-02T00:00:00Z";
                page.deliveries = List.of(d2);
                page.hasMore = false;
            }
            respondJson(ex, 200, page);
        });

        WebhookDeliveryList all = client.webhooks.listDeliveriesAutoPaginate(1);
        assertEquals(2, all.deliveries.size());
        assertFalse(all.hasMore);
    }

    // ------------------------------------------------------------------
    // Files
    // ------------------------------------------------------------------

    @Test
    void testFilesList() throws IOException {
        setHandler(ex -> {
            FileListResponse resp = new FileListResponse();
            FileObject f = new FileObject();
            f.id = "file_1";
            f.filename = "data.csv";
            f.purpose = "batch";
            f.bytes = 2048;
            resp.files = List.of(f);
            respondJson(ex, 200, resp);
        });

        List<FileObject> files = client.files.list();
        assertEquals(1, files.size());
        assertEquals("data.csv", files.get(0).filename);
    }

    @Test
    void testFilesListFallsBackToDataField() throws IOException {
        setHandler(ex -> {
            FileListResponse resp = new FileListResponse();
            FileObject f = new FileObject();
            f.id = "file_2";
            f.filename = "other.csv";
            resp.files = List.of();
            resp.data = List.of(f);
            respondJson(ex, 200, resp);
        });

        List<FileObject> files = client.files.list();
        assertEquals(1, files.size());
        assertEquals("file_2", files.get(0).id);
    }

    @Test
    void testFilesUpload() throws IOException {
        Path tempFile = Files.createTempFile("aiutils-sdk-test", ".txt");
        Files.write(tempFile, "hello sdk test".getBytes(StandardCharsets.UTF_8));

        AtomicReference<String> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertTrue(ex.getRequestHeaders().getFirst("Content-Type").startsWith("multipart/form-data"));
            capturedBody.set(readBody(ex));
            FileObject resp = new FileObject();
            resp.id = "file_uploaded_1";
            resp.filename = tempFile.getFileName().toString();
            resp.purpose = "fine-tune";
            resp.bytes = 14;
            respondJson(ex, 200, resp);
        });

        try {
            FileObject result = client.files.upload(tempFile.toString(), "fine-tune");
            assertEquals("file_uploaded_1", result.id);
            assertEquals("fine-tune", result.purpose);
            assertTrue(capturedBody.get().contains("name=\"file\""));
            assertTrue(capturedBody.get().contains(tempFile.getFileName().toString()));
            assertTrue(capturedBody.get().contains("name=\"purpose\""));
            assertTrue(capturedBody.get().contains("fine-tune"));
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    @Test
    void testFilesUploadMissingFileThrows() {
        assertThrows(IOException.class, () ->
                client.files.upload("/nonexistent/path/does-not-exist.txt", "batch"));
    }

    // ------------------------------------------------------------------
    // Audio (transcriptions)
    // ------------------------------------------------------------------

    @Test
    void testAudioTranscribeByUrl() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/audio/transcriptions", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"asr_1\",\"object\":\"audio.transcription\","
                    + "\"text\":\"hello world\",\"model\":\"whisper-1\","
                    + "\"dt_consumed\":2.0,\"created_at\":1700000000.0}");
        });

        AudioTranscription result = client.audio.transcribe(
                "whisper-1", "https://cdn.example.com/audio.mp3", "en", "technical meeting", 120);

        assertEquals("whisper-1", capturedBody.get().get("model").getAsString());
        assertEquals("https://cdn.example.com/audio.mp3", capturedBody.get().get("audio_url").getAsString());
        assertEquals("en", capturedBody.get().get("language").getAsString());
        assertEquals("technical meeting", capturedBody.get().get("prompt").getAsString());
        assertEquals(120, capturedBody.get().get("timeout").getAsInt());

        assertEquals("asr_1", result.id);
        assertEquals("audio.transcription", result.object);
        assertEquals("hello world", result.text);
        assertEquals("whisper-1", result.model);
        assertEquals(2.0, result.dtConsumed, 0.0001);
    }

    @Test
    void testAudioTranscribeOmitsOptionalFieldsWhenNull() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"asr_2\",\"object\":\"audio.transcription\","
                    + "\"text\":\"ok\",\"model\":\"whisper-1\",\"dt_consumed\":1.0,\"created_at\":1700000000.0}");
        });

        client.audio.transcribe("whisper-1", "https://cdn.example.com/a.wav");

        JsonObject body = capturedBody.get();
        assertEquals("whisper-1", body.get("model").getAsString());
        assertEquals("https://cdn.example.com/a.wav", body.get("audio_url").getAsString());
        assertFalse(body.has("language"));
        assertFalse(body.has("prompt"));
        assertFalse(body.has("timeout"));
    }

    @Test
    void testAudioTranscribeFileSendsDataUri() throws IOException {
        Path tempFile = Files.createTempFile("aiutils-sdk-audio", ".mp3");
        Files.write(tempFile, new byte[]{0x49, 0x44, 0x33, 0x04, 0x00});

        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/audio/transcriptions", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"asr_3\",\"object\":\"audio.transcription\","
                    + "\"text\":\"file speech\",\"model\":\"whisper-1\",\"dt_consumed\":1.0,\"created_at\":1700000000.0}");
        });

        try {
            AudioTranscription result = client.audio.transcribeFile("whisper-1", tempFile.toString());

            String audioUrl = capturedBody.get().get("audio_url").getAsString();
            assertTrue(audioUrl.startsWith("data:audio/mpeg;base64,"));
            String expectedBase64 = java.util.Base64.getEncoder()
                    .encodeToString(new byte[]{0x49, 0x44, 0x33, 0x04, 0x00});
            assertTrue(audioUrl.endsWith(expectedBase64));
            assertEquals("file speech", result.text);
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    @Test
    void testAudioTranscribeFileMissingThrows() {
        assertThrows(IOException.class, () ->
                client.audio.transcribeFile("whisper-1", "/nonexistent/audio/does-not-exist.mp3"));
    }

    // ------------------------------------------------------------------
    // Tools
    // ------------------------------------------------------------------

    @Test
    void testToolsGenres() throws IOException {
        setHandler(ex -> {
            ToolGenreListResponse resp = new ToolGenreListResponse();
            ToolGenre genre = new ToolGenre();
            genre.slug = "image-tools";
            genre.name = "Image Tools";
            ToolInfo tool = new ToolInfo();
            tool.slug = "bg-remover";
            tool.name = "Background Remover";
            genre.tools = List.of(tool);
            resp.genres = List.of(genre);
            respondJson(ex, 200, resp);
        });

        List<ToolGenre> genres = client.tools.genres();
        assertEquals(1, genres.size());
        assertEquals("bg-remover", genres.get(0).tools.get(0).slug);
    }

    @Test
    void testToolsExecute() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            assertTrue(ex.getRequestURI().getPath().contains("/bg-remover/execute"));
            ToolExecutionResult result = new ToolExecutionResult();
            result.status = "completed";
            result.generationId = "gen_tool_1";
            result.output = Map.of("url", "https://cdn.example.com/out.png");
            respondJson(ex, 200, result);
        });

        Map<String, Object> inputs = new HashMap<>();
        inputs.put("image_url", "https://cdn.example.com/in.png");

        ToolExecutionResult result = client.tools.execute("bg-remover", inputs);
        assertEquals("completed", result.status);
        assertEquals("https://cdn.example.com/in.png",
                capturedBody.get().getAsJsonObject("inputs").get("image_url").getAsString());
        assertEquals("https://cdn.example.com/out.png", result.output.get("url"));
    }

    @Test
    void testToolsExecuteWithNilInputs() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ToolExecutionResult result = new ToolExecutionResult();
            result.status = "completed";
            respondJson(ex, 200, result);
        });

        ToolExecutionResult result = client.tools.execute("no-input-tool", null);
        assertEquals("completed", result.status);
        assertEquals(0, capturedBody.get().getAsJsonObject("inputs").size());
    }

    // ------------------------------------------------------------------
    // Batch
    // ------------------------------------------------------------------

    @Test
    void testBatchCreate() throws IOException {
        setHandler(ex -> {
            BatchResponse resp = new BatchResponse();
            resp.batchId = "batch_1";
            resp.status = "queued";
            respondJson(ex, 200, resp);
        });

        BatchRequestItem item = new BatchRequestItem();
        item.method = "POST";
        item.path = "/v1/chat/completions";
        item.body = Map.of("model", "gpt-test");

        BatchResponse resp = client.batch.create(List.of(item));
        assertEquals("batch_1", resp.batchId);
        assertEquals("queued", resp.status);
    }

    @Test
    void testBatchCreateMultiple() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            BatchResponse resp = new BatchResponse();
            resp.batchId = "batch_2";
            resp.status = "queued";
            BatchResultItem r1 = new BatchResultItem();
            r1.status = 200;
            BatchResultItem r2 = new BatchResultItem();
            r2.status = 200;
            resp.results = List.of(r1, r2);
            respondJson(ex, 200, resp);
        });

        BatchRequestItem item1 = new BatchRequestItem();
        item1.method = "POST";
        item1.path = "/v1/chat/completions";
        item1.body = Map.of("model", "gpt-a");

        BatchRequestItem item2 = new BatchRequestItem();
        item2.method = "POST";
        item2.path = "/v1/embeddings";
        item2.body = Map.of("model", "embed-a");

        BatchResponse resp = client.batch.create(List.of(item1, item2));
        assertEquals(2, capturedBody.get().getAsJsonArray("requests").size());
        assertEquals(2, resp.results.size());
    }

    @Test
    void testBatchStatus() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/batch_1"));
            BatchResponse resp = new BatchResponse();
            resp.batchId = "batch_1";
            resp.status = "completed";
            respondJson(ex, 200, resp);
        });

        BatchResponse resp = client.batch.status("batch_1");
        assertEquals("completed", resp.status);
    }

    // ------------------------------------------------------------------
    // Teams
    // ------------------------------------------------------------------

    @Test
    void testTeamsCreate() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            Team team = new Team();
            team.id = "team_1";
            team.name = "Engineering";
            team.ownerId = "dev_1";
            respondJson(ex, 200, team);
        });

        Team team = client.teams.create("Engineering");
        assertEquals("Engineering", capturedBody.get().get("name").getAsString());
        assertEquals("team_1", team.id);
    }

    @Test
    void testTeamsList() throws IOException {
        setHandler(ex -> {
            TeamListResponse resp = new TeamListResponse();
            Team t = new Team();
            t.id = "team_1";
            t.name = "Engineering";
            resp.teams = List.of(t);
            respondJson(ex, 200, resp);
        });

        List<Team> teams = client.teams.list();
        assertEquals(1, teams.size());
        assertEquals("Engineering", teams.get(0).name);
    }

    @Test
    void testTeamsGet() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/team_1"));
            Team team = new Team();
            team.id = "team_1";
            team.name = "Engineering";
            TeamMember member = new TeamMember();
            member.developerId = "dev_1";
            member.role = "owner";
            team.members = List.of(member);
            respondJson(ex, 200, team);
        });

        Team team = client.teams.get("team_1");
        assertEquals(1, team.members.size());
        assertEquals("owner", team.members.get(0).role);
    }

    @Test
    void testTeamsAddMember() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{}");
        });

        client.teams.addMember("team_1", "dev_2", null);
        assertEquals("dev_2", capturedBody.get().get("developer_id").getAsString());
        assertEquals("member", capturedBody.get().get("role").getAsString());
    }

    @Test
    void testTeamsAddMemberWithExplicitRole() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{}");
        });

        client.teams.addMember("team_1", "dev_3", "admin");
        assertEquals("admin", capturedBody.get().get("role").getAsString());
    }

    @Test
    void testTeamsRemoveMember() throws IOException {
        AtomicReference<String> capturedMethod = new AtomicReference<>();
        AtomicReference<String> capturedPath = new AtomicReference<>();
        setHandler(ex -> {
            capturedMethod.set(ex.getRequestMethod());
            capturedPath.set(ex.getRequestURI().getPath());
            respondEmpty(ex, 200);
        });

        client.teams.removeMember("team_1", "dev_2");
        assertEquals("DELETE", capturedMethod.get());
        assertTrue(capturedPath.get().endsWith("/team_1/members/dev_2"));
    }

    @Test
    void testTeamsAssignKey() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{}");
        });

        client.teams.assignKey("key_1", "team_1");
        assertEquals("key_1", capturedBody.get().get("key_id").getAsString());
        assertEquals("team_1", capturedBody.get().get("team_id").getAsString());
    }

    @Test
    void testTeamsListKeys() throws IOException {
        setHandler(ex -> {
            TeamKeyListResponse resp = new TeamKeyListResponse();
            TeamKey key = new TeamKey();
            key.keyId = "key_1";
            key.prefix = "sk_live_";
            key.label = "prod key";
            key.scopes = List.of("chat", "images");
            resp.keys = List.of(key);
            respondJson(ex, 200, resp);
        });

        List<TeamKey> keys = client.teams.listKeys("team_1");
        assertEquals(1, keys.size());
        assertEquals("prod key", keys.get(0).label);
        assertEquals(2, keys.get(0).scopes.size());
    }

    // ------------------------------------------------------------------
    // Usage
    // ------------------------------------------------------------------

    @Test
    void testUsageRequests() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=10"));
            assertTrue(ex.getRequestURI().getQuery().contains("model=gpt-test"));
            assertTrue(ex.getRequestURI().getQuery().contains("status=success"));
            UsageRequestList resp = new UsageRequestList();
            UsageRequestEntry entry = new UsageRequestEntry();
            entry.id = "req_1";
            entry.model = "gpt-test";
            entry.status = 200;
            resp.requests = List.of(entry);
            resp.hasMore = false;
            respondJson(ex, 200, resp);
        });

        UsageRequestList resp = client.usage.requests(10, "gpt-test", "success", null);
        assertEquals(1, resp.requests.size());
        assertEquals("req_1", resp.requests.get(0).id);
    }

    @Test
    void testUsageByKey() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("days=7"));
            KeyUsageReport resp = new KeyUsageReport();
            resp.periodDays = 7;
            KeyUsage usage = new KeyUsage();
            usage.keyId = "key_1";
            usage.requestCount = 42;
            resp.keys = List.of(usage);
            respondJson(ex, 200, resp);
        });

        KeyUsageReport resp = client.usage.byKey(7);
        assertEquals(7, resp.periodDays);
        assertEquals(42, resp.keys.get(0).requestCount);
    }

    @Test
    void testUsageAnalyticsDaily() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("days=30"));
            respondRawJson(ex, 200, "{\"days\":30,\"total_requests\":150}");
        });

        Map<String, Object> resp = client.usage.analyticsDaily(0);
        assertEquals(30.0, (Double) resp.get("days"));
        assertEquals(150.0, (Double) resp.get("total_requests"));
    }

    @Test
    void testUsageAnalyticsByModel() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/by-model"));
            respondRawJson(ex, 200, "{\"models\":[{\"model\":\"gpt-test\",\"count\":10}]}");
        });

        Map<String, Object> resp = client.usage.analyticsByModel(30);
        assertNotNull(resp.get("models"));
    }

    @Test
    void testUsageAnalyticsByProvider() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getPath().endsWith("/by-provider"));
            respondRawJson(ex, 200, "{\"providers\":[{\"provider\":\"openai\",\"count\":5}]}");
        });

        Map<String, Object> resp = client.usage.analyticsByProvider(30);
        assertNotNull(resp.get("providers"));
    }

    @Test
    void testUsageAnalyticsTopEndpoints() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=5"));
            respondRawJson(ex, 200, "{\"endpoints\":[{\"endpoint\":\"/v1/chat/completions\",\"count\":20}]}");
        });

        Map<String, Object> resp = client.usage.analyticsTopEndpoints(30, 5);
        assertNotNull(resp.get("endpoints"));
    }

    // ------------------------------------------------------------------
    // Referrals
    // ------------------------------------------------------------------

    @Test
    void testReferralsStatus() throws IOException {
        setHandler(ex -> {
            ReferralStatus resp = new ReferralStatus();
            resp.referralCode = "REF123";
            resp.referralUrl = "https://aiutils.io/r/REF123";
            resp.rewardDT = 50;
            resp.totalReferrals = 3;
            resp.totalEarnedDT = 150;
            respondJson(ex, 200, resp);
        });

        ReferralStatus resp = client.referrals.status();
        assertEquals("REF123", resp.referralCode);
        assertEquals(3, resp.totalReferrals);
    }

    @Test
    void testReferralsEnroll() throws IOException {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            ReferralEnrollResult resp = new ReferralEnrollResult();
            resp.status = "enrolled";
            resp.referralCode = "NEWCODE";
            resp.referralUrl = "https://aiutils.io/r/NEWCODE";
            respondJson(ex, 200, resp);
        });

        ReferralEnrollResult resp = client.referrals.enroll();
        assertEquals("enrolled", resp.status);
        assertEquals("NEWCODE", resp.referralCode);
    }

    @Test
    void testReferralsClaim() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            ReferralClaimResult resp = new ReferralClaimResult();
            resp.status = "claimed";
            resp.rewardDT = 25;
            resp.referralCode = "FRIEND1";
            respondJson(ex, 200, resp);
        });

        ReferralClaimResult resp = client.referrals.claim("FRIEND1");
        assertEquals("FRIEND1", capturedBody.get().get("referral_code").getAsString());
        assertEquals("claimed", resp.status);
        assertEquals(25, resp.rewardDT);
    }

    // ------------------------------------------------------------------
    // Account
    // ------------------------------------------------------------------

    @Test
    void testAccountMe() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/account", ex.getRequestURI().getPath());
            AccountModel acct = new AccountModel();
            acct.id = "dev_abc12345";
            acct.portalUserId = 9L;
            acct.displayName = "Ada Lovelace";
            acct.accountType = "payg";
            acct.status = "active";
            acct.createdAt = "2026-01-01T00:00:00Z";
            respondJson(ex, 200, acct);
        });

        AccountModel acct = client.account().me();
        assertEquals("dev_abc12345", acct.id);
        assertEquals("Ada Lovelace", acct.displayName);
        assertEquals("payg", acct.accountType);
        assertEquals("active", acct.status);
    }

    @Test
    void testAccountProfile() throws IOException {
        setHandler(ex -> {
            assertEquals("/v1/account/profile", ex.getRequestURI().getPath());
            AccountProfile profile = new AccountProfile();
            profile.id = "dev_1";
            profile.fullName = "Grace Hopper";
            profile.email = "grace@example.com";
            profile.country = "US";
            respondJson(ex, 200, profile);
        });

        AccountProfile profile = client.account().profile();
        assertEquals("Grace Hopper", profile.fullName);
        assertEquals("grace@example.com", profile.email);
    }

    @Test
    void testAccountAudit() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=5"));
            assertTrue(ex.getRequestURI().getQuery().contains("resource_type=vault"));
            assertTrue(ex.getRequestURI().getQuery().contains("action=vault.subscribe"));
            respondRawJson(ex, 200, "{\"count\":1,\"entries\":[{\"id\":\"a1\","
                    + "\"action\":\"vault.subscribe\",\"resource_type\":\"vault\","
                    + "\"resource_id\":\"vl_1\",\"created_at\":\"2026-01-01T00:00:00Z\"}]}");
        });

        List<Map<String, Object>> entries = client.account().audit("vault", "vault.subscribe", 5);
        assertEquals(1, entries.size());
        assertEquals("vault.subscribe", entries.get(0).get("action"));
        assertEquals("vl_1", entries.get(0).get("resource_id"));
    }

    @Test
    void testAccountNotifications() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=10"));
            assertTrue(ex.getRequestURI().getQuery().contains("unread_only=true"));
            NotificationList list = new NotificationList();
            list.count = 1;
            list.unread = 1;
            NotificationItem item = new NotificationItem();
            item.id = "ntf_1";
            item.type = "vault.renewal_failed";
            item.title = "Vault renewal could not be charged";
            item.body = "Top up to keep adding files.";
            item.isRead = false;
            item.actionUrl = "/billing/top-up";
            item.createdAt = "2026-01-01T00:00:00Z";
            list.items = List.of(item);
            respondJson(ex, 200, list);
        });

        NotificationList list = client.account().notifications(true, 10);
        assertEquals(1, list.count);
        assertEquals(1, list.unread);
        assertEquals("ntf_1", list.items.get(0).id);
        assertEquals("/billing/top-up", list.items.get(0).actionUrl);
        assertFalse(list.items.get(0).isRead);
    }

    @Test
    void testAccountMarkNotificationsRead() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/notifications/read", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"marked\":3}");
        });

        int marked = client.account().markNotificationsRead("ntf_1");
        assertEquals("ntf_1", capturedBody.get().get("notification_id").getAsString());
        assertEquals(3, marked);
    }

    @Test
    void testAccountMarkAllNotificationsReadSendsEmptyBody() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"marked\":0}");
        });

        assertEquals(0, client.account().markNotificationsRead(null));
        assertEquals(0, capturedBody.get().size());
    }

    @Test
    void testAccountDisplayLabelUsesDisplayName() throws IOException {
        setHandler(ex -> {
            AccountModel acct = new AccountModel();
            acct.id = "dev_abc12345";
            acct.displayName = "Grace Hopper";
            respondJson(ex, 200, acct);
        });

        assertEquals("Grace Hopper", client.account().displayLabel());
    }

    @Test
    void testAccountDisplayLabelFallsBackToTruncatedId() throws IOException {
        setHandler(ex -> {
            AccountModel acct = new AccountModel();
            acct.id = "dev_abcdef123456";
            respondJson(ex, 200, acct);
        });

        assertEquals("Account dev_abcd", client.account().displayLabel());
    }

    // ------------------------------------------------------------------
    // Vault
    // ------------------------------------------------------------------

    @Test
    void testVaultTiers() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/vault/tiers", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"period_days\":30,\"tiers\":["
                    + "{\"tier\":\"vault_15\",\"capacity_bytes\":16106127360,"
                    + "\"capacity_gb\":15,\"monthly_dt\":2000}]}");
        });

        List<Map<String, Object>> tiers = client.vault().tiers();
        assertEquals(1, tiers.size());
        assertEquals("vault_15", tiers.get(0).get("tier"));
        assertEquals(15.0, (Double) tiers.get(0).get("capacity_gb"), 0.0001);
        assertEquals(2000.0, (Double) tiers.get(0).get("monthly_dt"), 0.0001);
    }

    @Test
    void testVaultGet() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/vault", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"vault\":{\"id\":\"vl_1\",\"tier\":\"vault_50\","
                    + "\"capacity_bytes\":53687091200,\"bytes_used\":1024,"
                    + "\"bytes_available\":53687090176,\"status\":\"active\","
                    + "\"monthly_dt\":5000,\"current_period_end\":\"2026-02-01T00:00:00Z\"},"
                    + "\"note\":null}");
        });

        VaultModel vault = client.vault().get();
        assertNotNull(vault);
        assertEquals("vl_1", vault.id);
        assertEquals("vault_50", vault.tier);
        assertEquals(5000, vault.monthlyDT.intValue());
        assertEquals(1024L, vault.bytesUsed.longValue());
    }

    @Test
    void testVaultGetReturnsNullWhenNoVault() throws IOException {
        setHandler(ex -> respondRawJson(ex, 200, "{\"vault\":null,"
                + "\"note\":\"No vault. Files are deleted 10 days after upload.\"}"));

        assertNull(client.vault().get());
    }

    @Test
    void testVaultSubscribe() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/vault", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"vault_id\":\"vl_1\",\"tier\":\"vault_15\","
                    + "\"reason\":\"subscribe\",\"capacity_bytes\":16106127360,"
                    + "\"monthly_dt\":2000,\"status\":\"active\","
                    + "\"current_period_end\":\"2026-02-01T00:00:00Z\","
                    + "\"dt_charged\":2000}");
        });

        VaultModel vault = client.vault().subscribe("vault_15");
        assertEquals("vault_15", capturedBody.get().get("tier").getAsString());
        assertEquals("vl_1", vault.vaultId);
        assertEquals(2000, vault.dtCharged.intValue());
        assertEquals("active", vault.status);
    }

    @Test
    void testVaultSubscribeRejectsUnknownTier() {
        assertThrows(IllegalArgumentException.class, () -> client.vault().subscribe("vault_999"));
    }

    @Test
    void testVaultChangeTier() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("PATCH", ex.getRequestMethod());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"vault_id\":\"vl_1\",\"previous_tier\":\"vault_15\","
                    + "\"tier\":\"vault_50\",\"change\":\"upgrade\",\"dt_charged\":3000}");
        });

        VaultModel vault = client.vault().changeTier("vault_50");
        assertEquals("vault_50", capturedBody.get().get("tier").getAsString());
        assertEquals("upgrade", vault.change);
        assertEquals("vault_15", vault.previousTier);
    }

    @Test
    void testVaultCharges() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("limit=5"));
            respondRawJson(ex, 200, "{\"count\":1,\"charges\":[{\"id\":\"c1\","
                    + "\"tier\":\"vault_15\",\"dt_amount\":2000,\"reason\":\"subscribe\","
                    + "\"status\":\"charged\",\"created_at\":\"2026-01-01T00:00:00Z\"}]}");
        });

        List<Map<String, Object>> charges = client.vault().charges(5);
        assertEquals(1, charges.size());
        assertEquals("subscribe", charges.get(0).get("reason"));
    }

    // ------------------------------------------------------------------
    // RAG
    // ------------------------------------------------------------------

    @Test
    void testRagCreateCollection() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/rag/collections", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"col_1\",\"name\":\"handbook\","
                    + "\"kind\":\"user\",\"description\":\"Company policy\","
                    + "\"dimension\":1024,\"embedding_model\":\"bge-m3\","
                    + "\"created_at\":\"2026-01-01T00:00:00Z\"}");
        });

        RagCollection coll = client.rag().createCollection("handbook", "user", "Company policy");
        assertEquals("handbook", capturedBody.get().get("name").getAsString());
        assertEquals("user", capturedBody.get().get("kind").getAsString());
        assertEquals("col_1", coll.id);
        assertEquals("bge-m3", coll.embeddingModel);
        assertEquals(1024, coll.dimension.intValue());
    }

    @Test
    void testRagListCollections() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            respondRawJson(ex, 200, "{\"total\":1,\"collections\":[{\"id\":\"col_1\","
                    + "\"name\":\"handbook\",\"kind\":\"user\",\"description\":\"Policy\","
                    + "\"dimension\":1024,\"embedding_model\":\"bge-m3\","
                    + "\"document_count\":3,\"chunk_count\":12,"
                    + "\"created_at\":\"2026-01-01T00:00:00Z\"}]}");
        });

        List<RagCollection> collections = client.rag().listCollections();
        assertEquals(1, collections.size());
        assertEquals(3, collections.get(0).documentCount.intValue());
        assertEquals(12, collections.get(0).chunkCount.intValue());
    }

    @Test
    void testRagIngest() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/rag/ingest", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"document_id\":\"doc_1\","
                    + "\"collection\":\"handbook\",\"chunks\":4,\"skipped\":false}");
        });

        Map<String, Object> meta = new HashMap<>();
        meta.put("source", "api");
        RagIngestResult result = client.rag().ingest(
                "handbook", "Refunds are issued within 7 days.", "Refund Policy",
                "text", "policy.pdf", "user", meta);
        assertEquals("handbook", capturedBody.get().get("collection").getAsString());
        assertEquals("policy.pdf", capturedBody.get().get("source_ref").getAsString());
        assertEquals("doc_1", result.documentId);
        assertEquals(4, result.chunks.intValue());
        assertFalse(result.skipped);
    }

    @Test
    void testRagSearch() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/rag/search", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"count\":1,\"query\":\"how do refunds work\","
                    + "\"results\":[{\"id\":\"chunk_1\","
                    + "\"content\":\"Refunds are issued within 7 days.\","
                    + "\"score\":0.85,\"semantic_score\":0.9,\"keyword_score\":0.5,"
                    + "\"rerank_score\":0.95,\"collection\":\"handbook\","
                    + "\"title\":\"Refund Policy\",\"source_ref\":\"policy.pdf\","
                    + "\"chunk_index\":3,\"document_id\":\"doc_1\"}]}");
        });

        List<RagHit> hits = client.rag().search(
                "how do refunds work", "handbook", 5, 0.7, true, false);
        assertEquals("handbook", capturedBody.get().get("collection").getAsString());
        assertEquals(5, capturedBody.get().get("top_k").getAsInt());
        assertEquals(0.7, capturedBody.get().get("semantic_weight").getAsDouble(), 0.0001);
        assertTrue(capturedBody.get().get("rerank").getAsBoolean());

        assertEquals(1, hits.size());
        RagHit hit = hits.get(0);
        assertEquals("chunk_1", hit.id);
        assertEquals("Refunds are issued within 7 days.", hit.content);
        assertEquals(0.85, hit.score, 0.0001);
        assertEquals(0.95, hit.rerankScore, 0.0001);
        assertEquals(3, hit.chunkIndex.intValue());
        assertEquals("doc_1", hit.documentId);
    }

    @Test
    void testRagCorpora() throws IOException {
        setHandler(ex -> {
            String query = ex.getRequestURI().getQuery();
            assertTrue(query.contains("samples=true"));
            assertTrue(query.contains("family=legal"));
            respondRawJson(ex, 200, "{\"count\":1,\"corpora\":[{\"name\":\"statutes\","
                    + "\"family\":\"legal\",\"approx_rows\":120000,"
                    + "\"sample\":\"A short excerpt.\"}]}");
        });

        List<Map<String, Object>> corpora = client.rag().corpora("legal", true);
        assertEquals(1, corpora.size());
        assertEquals("statutes", corpora.get(0).get("name"));
        assertEquals("legal", corpora.get(0).get("family"));
    }

    @Test
    void testRagSearchCorpora() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/rag/corpora/search", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"query\":\"tax\",\"searched\":[\"statutes\"],"
                    + "\"hits\":[{\"corpus\":\"statutes\",\"family\":\"legal\","
                    + "\"content\":\"passage\",\"similarity\":0.82}],"
                    + "\"returned_nothing\":[],\"failed\":[]}");
        });

        Map<String, Object> resp = client.rag().searchCorpora(
                "tax", List.of("statutes"), 5, 0.5);
        assertEquals("tax", capturedBody.get().get("query").getAsString());
        assertEquals(5, capturedBody.get().get("top_k").getAsInt());
        assertEquals(0.5, capturedBody.get().get("min_similarity").getAsDouble(), 0.0001);
        assertNotNull(resp.get("hits"));
    }

    @Test
    void testRagSearchCorporaRejectsEmptyList() {
        assertThrows(IllegalArgumentException.class, () ->
                client.rag().searchCorpora("tax", List.of(), 5, 0.5));
    }

    @Test
    void testRagListDocuments() throws IOException {
        setHandler(ex -> {
            assertTrue(ex.getRequestURI().getQuery().contains("collection=handbook"));
            respondRawJson(ex, 200, "{\"total\":1,\"documents\":[{\"id\":\"doc_1\","
                    + "\"title\":\"Refund Policy\",\"collection\":\"handbook\","
                    + "\"source_type\":\"text\",\"source_ref\":\"policy.pdf\","
                    + "\"chunk_count\":4,\"created_at\":\"2026-01-01T00:00:00Z\"}]}");
        });

        List<RagDocument> documents = client.rag().listDocuments("handbook");
        assertEquals(1, documents.size());
        assertEquals("Refund Policy", documents.get(0).title);
        assertEquals("text", documents.get(0).sourceType);
    }

    // ------------------------------------------------------------------
    // Files.artifacts
    // ------------------------------------------------------------------

    @Test
    void testFilesArtifacts() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/artifacts", ex.getRequestURI().getPath());
            assertTrue(ex.getRequestURI().getQuery().contains("limit=10"));
            respondRawJson(ex, 200, "{\"count\":1,\"artifacts\":[{\"id\":\"f1\","
                    + "\"filename\":\"deck.html\",\"content_type\":\"text/html\","
                    + "\"bytes\":2048,\"created_at\":1700000000,\"expires_at\":null,"
                    + "\"retention\":\"Deleted 10 days after upload.\","
                    + "\"vaulted\":false,\"question\":\"How do refunds work?\","
                    + "\"run_id\":\"run_1\",\"mode\":\"deep\","
                    + "\"open_url\":\"/v1/files/f1/content\"}]}");
        });

        List<Map<String, Object>> artifacts = client.files.artifacts(10);
        assertEquals(1, artifacts.size());
        assertEquals("deck.html", artifacts.get(0).get("filename"));
        assertEquals("How do refunds work?", artifacts.get(0).get("question"));
    }

    @Test
    void testFilesMetadata() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/files/file-1", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"id\":\"file-1\",\"filename\":\"report.pdf\","
                    + "\"content_type\":\"application/pdf\",\"bytes_stored\":512,"
                    + "\"bytes_original\":1024,\"compression\":\"zstd\","
                    + "\"checksum_sha256\":\"abc123\",\"encrypted\":true,"
                    + "\"created_at\":1750000000,\"expires_at\":null,\"vaulted\":true,"
                    + "\"project_id\":\"proj-1\",\"uploaded_by_key_id\":\"key-1\","
                    + "\"purpose\":\"general\"}");
        });

        FileMetadata meta = client.files.metadata("file-1");
        assertEquals("report.pdf", meta.filename);
        assertEquals("abc123", meta.checksumSha256);
        assertTrue(meta.encrypted);
        assertTrue(meta.vaulted);
        assertNull(meta.expiresAt);
        assertEquals(Long.valueOf(1750000000L), meta.createdAt);
    }

    @Test
    void testFilesDownload() throws IOException {
        byte[] pdfBytes = "%PDF-1.4 fake contents".getBytes(StandardCharsets.UTF_8);
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/files/file-1/content", ex.getRequestURI().getPath());
            ex.getResponseHeaders().add("Content-Type", "application/pdf");
            ex.sendResponseHeaders(200, pdfBytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(pdfBytes);
            }
        });

        byte[] result = client.files.download("file-1");
        assertEquals(pdfBytes.length, result.length);
        assertTrue(new String(result, StandardCharsets.UTF_8).startsWith("%PDF"));
    }

    @Test
    void testFilesDelete() throws IOException {
        setHandler(ex -> {
            assertEquals("DELETE", ex.getRequestMethod());
            assertEquals("/v1/files/file-1", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"id\":\"file-1\",\"deleted\":true}");
        });

        assertTrue(client.files.delete("file-1"));
    }

    // ------------------------------------------------------------------
    // Errors
    // ------------------------------------------------------------------

    @Test
    void test401MapsToAuthenticationException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 401, "Invalid API key", null));

        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> client.wallet.balance());
        assertEquals("Invalid API key", ex.getMessage());
        assertEquals(401, ex.getStatusCode());
    }

    @Test
    void test402MapsToInsufficientDTException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 402, "Insufficient DT balance", null));

        InsufficientDTException ex = assertThrows(InsufficientDTException.class,
                () -> client.wallet.balance());
        assertEquals("Insufficient DT balance", ex.getMessage());
        assertEquals(402, ex.getStatusCode());
    }

    @Test
    void test403MapsToForbiddenException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 403, "Access denied", null));

        ForbiddenException ex = assertThrows(ForbiddenException.class,
                () -> client.wallet.balance());
        assertEquals("Access denied", ex.getMessage());
        assertEquals(403, ex.getStatusCode());
    }

    @Test
    void test429MapsToRateLimitExceptionWithRetryAfter() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 429, "Rate limit exceeded", "7"));

        RateLimitException ex = assertThrows(RateLimitException.class,
                () -> client.wallet.balance());
        assertEquals("Rate limit exceeded", ex.getMessage());
        assertEquals(429, ex.getStatusCode());
        assertEquals("7", ex.getRetryAfter());
    }

    @Test
    void test502MapsToProviderException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 502, "Upstream provider error", null));

        ProviderException ex = assertThrows(ProviderException.class,
                () -> client.wallet.balance());
        assertEquals("Upstream provider error", ex.getMessage());
        assertEquals(502, ex.getStatusCode());
    }

    @Test
    void test503MapsToProviderException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 503, "Provider unavailable", null));

        ProviderException ex = assertThrows(ProviderException.class,
                () -> client.wallet.balance());
        assertEquals("Provider unavailable", ex.getMessage());
        assertEquals(503, ex.getStatusCode());
    }

    @Test
    void test422MapsToApiException() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 422, "Validation failed", null));

        ApiException ex = assertThrows(ApiException.class, () -> client.wallet.balance());
        assertEquals("Validation failed", ex.getMessage());
        assertEquals(422, ex.getStatusCode());
    }

    @Test
    void testErrorMessageFormatFromErrorObject() throws IOException {
        setHandler(ex -> respondErrorMessage(ex, 400, "error.message field extracted", null));

        ApiException ex = assertThrows(ApiException.class, () -> client.wallet.balance());
        assertEquals("error.message field extracted", ex.getMessage());
    }

    @Test
    void testErrorMessageFormatFromDetailField() throws IOException {
        setHandler(ex -> respondErrorDetail(ex, 400, "detail field extracted"));

        ApiException ex = assertThrows(ApiException.class, () -> client.wallet.balance());
        assertEquals("detail field extracted", ex.getMessage());
    }

    @Test
    void testErrorMessageFallsBackToRawBodyWhenNotJson() throws IOException {
        setHandler(ex -> respondRawJson(ex, 500, "internal server exploded"));

        ApiException ex = assertThrows(ApiException.class, () -> client.wallet.balance());
        assertEquals("internal server exploded", ex.getMessage());
        assertEquals(500, ex.getStatusCode());
    }

    // ------------------------------------------------------------------
    // SseParser (unit-level, no HTTP server involved)
    // ------------------------------------------------------------------

    @Test
    void testSseParserParsesDataEventsAndDoneMarker() throws IOException {
        String raw = "data: {\"foo\":\"bar\"}\n\n" + "data: [DONE]\n\n";
        try (SseParser parser = new SseParser(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)))) {
            SseParser.SseEvent first = parser.next();
            assertNotNull(first);
            assertFalse(first.isDone());
            assertEquals("{\"foo\":\"bar\"}", first.getData());

            SseParser.SseEvent second = parser.next();
            assertNotNull(second);
            assertTrue(second.isDone());
            assertNull(second.getData());

            assertNull(parser.next());
        }
    }

    @Test
    void testSseParserSkipsCommentLinesAndBlankLines() throws IOException {
        String raw = ": this is a comment and should be skipped\n"
                + "\n"
                + "data: {\"x\":1}\n"
                + "\n"
                + ": another comment\n"
                + "data: [DONE]\n\n";
        try (SseParser parser = new SseParser(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)))) {
            SseParser.SseEvent event = parser.next();
            assertNotNull(event);
            assertFalse(event.isDone());
            assertEquals("{\"x\":1}", event.getData());

            SseParser.SseEvent done = parser.next();
            assertTrue(done.isDone());
        }
    }

    @Test
    void testSseParserReturnsNullAtEndOfStreamWithoutDoneMarker() throws IOException {
        String raw = "data: {\"only\":\"one\"}\n\n";
        try (SseParser parser = new SseParser(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)))) {
            SseParser.SseEvent event = parser.next();
            assertNotNull(event);
            assertEquals("{\"only\":\"one\"}", event.getData());

            assertNull(parser.next());
        }
    }

    @Test
    void testSseParserHandlesMultipleSequentialEvents() throws IOException {
        String raw = "data: {\"n\":1}\n\n"
                + "data: {\"n\":2}\n\n"
                + "data: {\"n\":3}\n\n"
                + "data: [DONE]\n\n";
        List<String> collected = new ArrayList<>();
        try (SseParser parser = new SseParser(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)))) {
            SseParser.SseEvent event;
            while ((event = parser.next()) != null && !event.isDone()) {
                collected.add(event.getData());
            }
        }
        assertEquals(List.of("{\"n\":1}", "{\"n\":2}", "{\"n\":3}"), collected);
    }
}
