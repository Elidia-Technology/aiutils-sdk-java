package io.aiutils.sdk;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import io.aiutils.sdk.models.GenerationModels.*;
import io.aiutils.sdk.resources.Generations;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JUnit 5 tests for the DC API generation record contract
 * (AIUT-4392 / E4-T1, {@code GET /v1/generations/{id}} and
 * {@code POST /v1/generations}).
 *
 * <p>Follows the same lightweight {@link com.sun.net.httpserver.HttpServer} stand-in
 * approach as {@link AiUtilsTest} / {@link MessagesTest}: a single handler per test
 * plays the role of the AiUtils Developer API. Kept as a separate test class because
 * {@code AiUtilsTest} is change-control locked.
 *
 * <p>The wire contract under test:
 * <pre>
 * {
 *   "id": "&lt;uuid&gt;",
 *   "status": "queued"|"running"|"completed"|"failed"|"timeout"|"cancelled",
 *   "model": "&lt;string&gt;",
 *   "progress": &lt;int 0..100&gt;,           // 100 only on completed; last value KEPT on failure
 *   "step": "&lt;status name&gt;",
 *   "output": null | &lt;object&gt;,
 *   "download_urls": ["&lt;url&gt;", ...],
 *   "dt_reserved": &lt;int&gt; | null,
 *   "dt_consumed": &lt;int&gt; | null,         // null until settled; 0 when the reserve was refunded
 *   "error": null | { "code": "&lt;string&gt;", "message": "&lt;string&gt;" },  // OBJECT, not a bare string
 *   "webhook_url": "&lt;url&gt;" | null,
 *   "created_at": "&lt;ISO-8601 string&gt;", // NOT a float epoch
 *   "completed_at": "&lt;ISO-8601 string&gt;" | null
 * }
 * </pre>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GenerationContractTest {

    private static final Gson GSON = new Gson();
    private static final String API_KEY = "test-api-key";

    /** Strict ISO-8601: {@code YYYY-MM-DDTHH:MM:SS[.fff]Z} or an offset. */
    private static final Pattern ISO_8601 = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?(Z|[+-]\\d{2}:\\d{2})$");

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
    // Test helpers (same style as AiUtilsTest / MessagesTest)
    // ------------------------------------------------------------------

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

    private String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private JsonObject readBodyAsJson(HttpExchange ex) throws IOException {
        return JsonParser.parseString(readBody(ex)).getAsJsonObject();
    }

    private static String fullRecordJson() {
        return "{"
                + "\"id\":\"gen_full_1\","
                + "\"status\":\"completed\","
                + "\"model\":\"gpt-test\","
                + "\"progress\":100,"
                + "\"step\":\"completed\","
                + "\"output\":{\"text\":\"done\",\"url\":\"https://cdn.example.com/out.png\"},"
                + "\"download_urls\":[\"https://cdn.example.com/out.png\"],"
                + "\"dt_reserved\":250,"
                + "\"dt_consumed\":null,"
                + "\"error\":null,"
                + "\"webhook_url\":\"https://myapp.example.com/hooks\","
                + "\"created_at\":\"2026-12-27T10:00:00Z\","
                + "\"completed_at\":\"2026-12-27T10:00:05Z\""
                + "}";
    }

    private static String failedRecordJson() {
        return "{"
                + "\"id\":\"gen_fail_1\","
                + "\"status\":\"failed\","
                + "\"model\":\"gpt-test\","
                + "\"progress\":42,"
                + "\"step\":\"failed\","
                + "\"output\":null,"
                + "\"download_urls\":[],"
                + "\"dt_reserved\":250,"
                + "\"dt_consumed\":0,"
                + "\"error\":{\"code\":\"provider_error\",\"message\":\"Upstream provider exploded\"},"
                + "\"webhook_url\":null,"
                + "\"created_at\":\"2026-12-27T10:00:00Z\","
                + "\"completed_at\":\"2026-12-27T10:00:02Z\""
                + "}";
    }

    // ------------------------------------------------------------------
    // GET /v1/generations/{id} - full wire record parsing
    // ------------------------------------------------------------------

    @Test
    void testGenerationGetParsesFullWireRecord() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertTrue(ex.getRequestURI().getPath().endsWith("/gen_full_1"));
            respondRawJson(ex, 200, fullRecordJson());
        });

        GenerationResponse resp = client.generations.get("gen_full_1");

        assertEquals("gen_full_1", resp.id);
        assertEquals("completed", resp.status);
        assertEquals("gpt-test", resp.model);
        assertEquals(100, resp.progress);
        assertEquals("completed", resp.step);
        assertNotNull(resp.output);
        assertEquals("done", resp.output.get("text"));
        assertEquals("https://cdn.example.com/out.png", resp.output.get("url"));
        assertEquals(List.of("https://cdn.example.com/out.png"), resp.downloadUrls);
        assertEquals(250.0, resp.dtReserved, 0.0001);
        assertNull(resp.dtConsumed, "dt_consumed stays null until settled");
        assertNull(resp.error, "a completed record carries no error object");
        assertEquals("https://myapp.example.com/hooks", resp.webhookUrl);
        assertEquals("2026-12-27T10:00:00Z", resp.createdAt);
        assertEquals("2026-12-27T10:00:05Z", resp.completedAt);
    }

    // ------------------------------------------------------------------
    // GET - a failed record keeps its last measured progress and carries
    // the {code, message} error OBJECT (never a bare string)
    // ------------------------------------------------------------------

    @Test
    void testGenerationFailedRecordKeepsProgressAndErrorObject() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertTrue(ex.getRequestURI().getPath().endsWith("/gen_fail_1"));
            respondRawJson(ex, 200, failedRecordJson());
        });

        GenerationResponse resp = client.generations.get("gen_fail_1");

        assertEquals("failed", resp.status);
        // The last measured progress is KEPT on failure, not reset to 0.
        assertEquals(42, resp.progress);
        assertEquals("failed", resp.step);
        assertNull(resp.output);
        assertTrue(resp.downloadUrls.isEmpty());
        assertEquals(250.0, resp.dtReserved, 0.0001);
        // dt_consumed 0 means the reserve was refunded.
        assertEquals(0.0, resp.dtConsumed, 0.0001);
        // error is an OBJECT with code + message, never a bare string.
        assertTrue(resp.error instanceof GenerationError, "error must deserialize as an object");
        assertNotNull(resp.error);
        assertEquals("provider_error", resp.error.code);
        assertEquals("Upstream provider exploded", resp.error.message);
        assertEquals("2026-12-27T10:00:00Z", resp.createdAt);
        assertEquals("2026-12-27T10:00:02Z", resp.completedAt);
    }

    /**
     * The contract says {@code error} is an object, not a bare string. A bare-string
     * error must never be silently surfaced as the parsed record - the SDK rejects it.
     */
    @Test
    void testGenerationRejectsBareStringError() {
        setHandler(ex -> respondRawJson(ex, 200,
                "{\"id\":\"gen_x\",\"status\":\"failed\",\"progress\":42,\"error\":\"boom\"}"));

        assertThrows(JsonSyntaxException.class, () -> client.generations.get("gen_x"),
                "a bare-string error must not parse into the error OBJECT");
    }

    // ------------------------------------------------------------------
    // POST /v1/generations (wait_for_completion=false) - queued async submit
    // ------------------------------------------------------------------

    @Test
    void testGenerationAsyncSubmitReturnsQueuedWithoutWaiting() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        AtomicInteger requestCount = new AtomicInteger();
        setHandler(ex -> {
            requestCount.incrementAndGet();
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/generations", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{"
                    + "\"id\":\"gen_async_1\","
                    + "\"status\":\"queued\","
                    + "\"model\":\"gpt-test\","
                    + "\"progress\":0,"
                    + "\"step\":\"queued\","
                    + "\"output\":null,"
                    + "\"download_urls\":[],"
                    + "\"dt_reserved\":250,"
                    + "\"dt_consumed\":null,"
                    + "\"error\":null,"
                    + "\"webhook_url\":null,"
                    + "\"created_at\":\"2026-12-27T10:00:00Z\","
                    + "\"completed_at\":null"
                    + "}");
        });

        GenerationRequest req = new GenerationRequest();
        req.model = "gpt-test";
        req.parameters = java.util.Map.of("prompt", "hi");
        req.waitForCompletion = false;
        req.timeout = 5;

        GenerationResponse resp = client.generations.create(req);

        // The request body must carry wait_for_completion=false.
        assertFalse(capturedBody.get().get("wait_for_completion").getAsBoolean());
        // The async submit returns a queued record immediately, without waiting.
        assertEquals("queued", resp.status);
        assertEquals("queued", resp.step);
        assertEquals(0, resp.progress);
        assertNotNull(resp.id, "the client polls the returned id");
        assertEquals("gen_async_1", resp.id);
        assertEquals(250.0, resp.dtReserved, 0.0001);
        assertNull(resp.dtConsumed, "dt_consumed stays null until settled");
        assertNull(resp.error);
        assertEquals(1, requestCount.get(), "wait_for_completion=false must not poll");
    }

    // ------------------------------------------------------------------
    // Poll loop semantics
    // ------------------------------------------------------------------

    /**
     * The poll loop in {@link Generations#create} keeps waiting on
     * "queued"/"running"/"processing" (including the pre-E4 alias "processing")
     * and stops on every terminal status. {@code isInflight} is the exact decision
     * predicate the loop uses; it is verified directly here (white-box) rather than
     * through a multi-poll {@code create()} call, whose fixed 3000 ms poll interval
     * would make the test sleep well over a second.
     */
    @Test
    void testGenerationPollLoopKeepWaitingVsStopDecision() throws Exception {
        Method isInflight = Generations.class.getDeclaredMethod("isInflight", String.class);
        isInflight.setAccessible(true);

        // Keep waiting on in-flight statuses (incl. the legacy "processing" alias).
        assertTrue((Boolean) isInflight.invoke(null, "queued"), "queued keeps the loop waiting");
        assertTrue((Boolean) isInflight.invoke(null, "running"), "running keeps the loop waiting");
        assertTrue((Boolean) isInflight.invoke(null, "processing"), "processing keeps the loop waiting");

        // Stop on every terminal status.
        assertFalse((Boolean) isInflight.invoke(null, "completed"), "completed is terminal");
        assertFalse((Boolean) isInflight.invoke(null, "failed"), "failed is terminal");
        assertFalse((Boolean) isInflight.invoke(null, "timeout"), "timeout is terminal");
        assertFalse((Boolean) isInflight.invoke(null, "cancelled"), "cancelled is terminal");
        // Unknown / absent status is treated as terminal (never polled forever).
        assertFalse((Boolean) isInflight.invoke(null, "unknown"), "unknown status is terminal");
        assertFalse((Boolean) isInflight.invoke(null, new Object[]{null}), "null status is terminal");
    }

    /**
     * When the initial POST response is already terminal, {@code create()} must return
     * immediately without polling - the loop short-circuits on the terminal status and
     * surfaces the failed record (kept progress, error object).
     */
    @Test
    void testGenerationCreateWithWaitStopsOnTerminalInitialStatus() throws IOException {
        AtomicInteger requestCount = new AtomicInteger();
        setHandler(ex -> {
            requestCount.incrementAndGet();
            assertEquals("POST", ex.getRequestMethod());
            respondRawJson(ex, 200, failedRecordJson());
        });

        GenerationRequest req = new GenerationRequest();
        req.model = "gpt-test";
        req.waitForCompletion = true;
        req.timeout = 5;

        GenerationResponse resp = client.generations.create(req);

        assertEquals("failed", resp.status);
        assertEquals(42, resp.progress);
        assertEquals("provider_error", resp.error.code);
        assertEquals("Upstream provider exploded", resp.error.message);
        assertEquals(1, requestCount.get(), "a terminal initial status must not be polled");
    }
}
