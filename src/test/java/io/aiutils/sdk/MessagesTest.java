package io.aiutils.sdk;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import io.aiutils.sdk.internal.SseParser;
import io.aiutils.sdk.models.MessageModels.*;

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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JUnit 5 tests for the Anthropic Messages surface ({@link io.aiutils.sdk.resources.Messages}).
 *
 * <p>Follows the same lightweight {@link com.sun.net.httpserver.HttpServer} stand-in
 * approach as {@link AiUtilsTest}: a single handler per test plays the role of the
 * AiUtils Developer API. Kept as a separate test class (rather than editing
 * {@link AiUtilsTest}) because {@code AiUtilsTest} is change-control locked.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MessagesTest {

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

    private void setHandler(HttpHandler handler) {
        handlerRef.set(handler);
    }

    private void respondRawJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    /**
     * Emit a real Anthropic SSE frame: {@code event: <name>} then
     * {@code data: <json>} then a blank line, plus the terminating
     * {@code data: [DONE]} marker.
     */
    private void respondSseAnthropic(HttpExchange ex, List<String> events, List<String> dataPayloads)
            throws IOException {
        ex.getResponseHeaders().add("Content-Type", "text/event-stream");
        ex.sendResponseHeaders(200, 0);
        try (OutputStream os = ex.getResponseBody()) {
            for (int i = 0; i < events.size(); i++) {
                os.write(("event: " + events.get(i) + "\n").getBytes(StandardCharsets.UTF_8));
                os.write(("data: " + dataPayloads.get(i) + "\n\n").getBytes(StandardCharsets.UTF_8));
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
    // client.messages wiring
    // ------------------------------------------------------------------

    @Test
    void testMessagesNamespaceIsWired() {
        assertNotNull(client.messages);
    }

    // ------------------------------------------------------------------
    // create (POST /v1/messages)
    // ------------------------------------------------------------------

    @Test
    void testMessagesCreate() throws IOException {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/messages", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\","
                    + "\"model\":\"claude-test\",\"content\":[{\"type\":\"text\",\"text\":\"Hello there\"}],"
                    + "\"stop_reason\":\"end_turn\",\"stop_sequence\":null,"
                    + "\"usage\":{\"input_tokens\":5,\"output_tokens\":12}}");
        });

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 1024;
        req.messages = List.of(new Message("user", "Hi"));

        MessageResponse resp = client.messages.create(req);
        assertEquals("msg_1", resp.id);
        assertEquals("message", resp.type);
        assertEquals("assistant", resp.role);
        assertEquals("claude-test", resp.model);
        assertEquals("Hello there", resp.content.get(0).text);
        assertEquals("end_turn", resp.stopReason);
        assertNull(resp.stopSequence);
        assertEquals(5, resp.usage.inputTokens.intValue());
        assertEquals(12, resp.usage.outputTokens.intValue());
    }

    @Test
    void testMessagesCreateSendsBody() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/messages", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"msg_2\",\"type\":\"message\",\"role\":\"assistant\","
                    + "\"model\":\"claude-test\",\"content\":[{\"type\":\"text\",\"text\":\"ok\"}],"
                    + "\"stop_reason\":\"end_turn\",\"stop_sequence\":null,"
                    + "\"usage\":{\"input_tokens\":1,\"output_tokens\":1}}");
        });

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 256;
        req.system = "You are a helpful assistant.";
        req.temperature = 0.7;
        req.topP = 0.9;
        req.topK = 40;
        req.stopSequences = List.of("\n\n", "END");
        req.messages = List.of(new Message("user", "Explain SDKs"));

        client.messages.create(req);

        JsonObject body = capturedBody.get();
        assertEquals("claude-test", body.get("model").getAsString());
        assertEquals(256, body.get("max_tokens").getAsInt());
        assertEquals("You are a helpful assistant.", body.get("system").getAsString());
        assertEquals(0.7, body.get("temperature").getAsDouble(), 0.0001);
        assertEquals(0.9, body.get("top_p").getAsDouble(), 0.0001);
        assertEquals(40, body.get("top_k").getAsInt());
        assertEquals(2, body.getAsJsonArray("stop_sequences").size());
        assertEquals("user", body.getAsJsonArray("messages").get(0)
                .getAsJsonObject().get("role").getAsString());
        assertEquals("Explain SDKs", body.getAsJsonArray("messages").get(0)
                .getAsJsonObject().get("content").getAsString());
    }

    @Test
    void testMessagesCreateWithContentBlocks() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{\"id\":\"msg_3\",\"type\":\"message\",\"role\":\"assistant\","
                    + "\"model\":\"claude-test\",\"content\":[{\"type\":\"text\",\"text\":\"ok\"}],"
                    + "\"stop_reason\":\"end_turn\",\"stop_sequence\":null,"
                    + "\"usage\":{\"input_tokens\":1,\"output_tokens\":1}}");
        });

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 256;
        req.messages = List.of(new Message("user", List.of(new MessageContent("text", "Block one"))));

        client.messages.create(req);

        JsonObject body = capturedBody.get();
        JsonObject msg0 = body.getAsJsonArray("messages").get(0).getAsJsonObject();
        assertTrue(msg0.get("content").isJsonArray());
        JsonArray content = msg0.getAsJsonArray("content");
        assertEquals(1, content.size());
        assertEquals("text", content.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals("Block one", content.get(0).getAsJsonObject().get("text").getAsString());
    }

    // ------------------------------------------------------------------
    // stream (POST /v1/messages/stream)
    // ------------------------------------------------------------------

    @Test
    void testMessagesStream() throws IOException {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/messages/stream", ex.getRequestURI().getPath());
            respondSseAnthropic(ex,
                    List.of("message_start", "content_block_start", "content_block_delta",
                            "content_block_delta", "content_block_stop", "message_delta",
                            "message_stop"),
                    List.of(
                            "{\"type\":\"message_start\",\"message\":{\"id\":\"msg_s1\",\"type\":\"message\","
                                    + "\"role\":\"assistant\",\"model\":\"claude-test\",\"content\":[],"
                                    + "\"usage\":{\"input_tokens\":5,\"output_tokens\":0}}}",
                            "{\"type\":\"content_block_start\",\"index\":0,"
                                    + "\"content_block\":{\"type\":\"text\",\"text\":\"\"}}",
                            "{\"type\":\"content_block_delta\",\"index\":0,"
                                    + "\"delta\":{\"type\":\"text_delta\",\"text\":\"Hello\"}}",
                            "{\"type\":\"content_block_delta\",\"index\":0,"
                                    + "\"delta\":{\"type\":\"text_delta\",\"text\":\" world\"}}",
                            "{\"type\":\"content_block_stop\",\"index\":0}",
                            "{\"type\":\"message_delta\","
                                    + "\"delta\":{\"stop_reason\":\"end_turn\",\"stop_sequence\":null},"
                                    + "\"usage\":{\"output_tokens\":15}}",
                            "{\"type\":\"message_stop\"}"));
        });

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 1024;
        req.messages = List.of(new Message("user", "Hi"));

        List<MessageStreamEvent> events = new ArrayList<>();
        try (var stream = client.messages.stream(req)) {
            for (MessageStreamEvent ev : stream) {
                events.add(ev);
            }
        }

        assertEquals(7, events.size());
        assertEquals("message_start", events.get(0).type);
        assertEquals("assistant", events.get(0).message.role);
        assertEquals("claude-test", events.get(0).message.model);
        assertEquals(5, events.get(0).message.usage.inputTokens.intValue());
        assertEquals("content_block_start", events.get(1).type);
        assertEquals(0, events.get(1).index.intValue());
        assertEquals("text", events.get(1).contentBlock.type);
        assertEquals("content_block_delta", events.get(2).type);
        assertEquals("Hello", events.get(2).delta.text);
        assertEquals(" world", events.get(3).delta.text);
        assertEquals("content_block_stop", events.get(4).type);
        assertEquals(0, events.get(4).index.intValue());
        assertEquals("message_delta", events.get(5).type);
        assertEquals("end_turn", events.get(5).delta.stopReason);
        assertNull(events.get(5).delta.stopSequence);
        assertEquals(15, events.get(5).usage.outputTokens.intValue());
        assertEquals("message_stop", events.get(6).type);
    }

    @Test
    void testMessagesStreamSendsStreamTrue() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            capturedBody.set(readBodyAsJson(ex));
            respondSseAnthropic(ex, List.of("message_start"),
                    List.of("{\"type\":\"message_start\",\"message\":{\"id\":\"msg_s2\",\"type\":\"message\","
                            + "\"role\":\"assistant\",\"model\":\"claude-test\",\"content\":[],"
                            + "\"usage\":{\"input_tokens\":1,\"output_tokens\":0}}}"));
        });

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 100;
        req.messages = List.of(new Message("user", "Hi"));

        try (var stream = client.messages.stream(req)) {
            for (MessageStreamEvent ev : stream) {
                // consume the stream
            }
        }

        assertTrue(capturedBody.get().get("stream").getAsBoolean());
    }

    @Test
    void testMessagesStreamReturnsNullAfterDone() throws IOException {
        setHandler(ex -> respondSseAnthropic(ex, List.of("message_stop"),
                List.of("{\"type\":\"message_stop\"}")));

        MessageRequest req = new MessageRequest();
        req.model = "claude-test";
        req.maxTokens = 100;
        req.messages = List.of(new Message("user", "Hi"));

        try (var stream = client.messages.stream(req)) {
            assertNotNull(stream.next());
            assertNull(stream.next());
        }
    }

    // ------------------------------------------------------------------
    // SseParser handling of the Anthropic event:/data: frame
    // ------------------------------------------------------------------

    @Test
    void testSseParserHandlesAnthropicEventAndDataLines() throws IOException {
        String raw = "event: message_start\n"
                + "data: {\"type\":\"message_start\"}\n\n"
                + "event: content_block_delta\n"
                + "data: {\"type\":\"content_block_delta\",\"delta\":{\"text\":\"Hi\"}}\n\n"
                + "data: [DONE]\n\n";
        try (SseParser parser = new SseParser(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)))) {
            SseParser.SseEvent first = parser.next();
            assertNotNull(first);
            assertFalse(first.isDone());
            assertEquals("{\"type\":\"message_start\"}", first.getData());

            SseParser.SseEvent second = parser.next();
            assertNotNull(second);
            assertFalse(second.isDone());
            assertEquals("{\"type\":\"content_block_delta\",\"delta\":{\"text\":\"Hi\"}}", second.getData());

            SseParser.SseEvent done = parser.next();
            assertNotNull(done);
            assertTrue(done.isDone());
            assertNull(done.getData());
        }
    }
}
