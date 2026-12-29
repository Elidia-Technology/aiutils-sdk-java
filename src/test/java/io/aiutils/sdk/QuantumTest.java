package io.aiutils.sdk;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import io.aiutils.sdk.errors.ApiException;
import io.aiutils.sdk.models.QuantumModels.*;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JUnit 5 tests for the Quantum surface ({@link io.aiutils.sdk.resources.Quantum}):
 * {@code GET /v1/quantum/backends}, {@code POST /v1/quantum/circuits},
 * {@code GET /v1/quantum/circuits/{job_id}} and {@code POST /v1/quantum/anneal}.
 *
 * <p>Follows the same lightweight {@link com.sun.net.httpserver.HttpServer} stand-in
 * approach as {@link MessagesTest} / {@link GenerationContractTest}.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class QuantumTest {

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

    private String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private JsonObject readBodyAsJson(HttpExchange ex) throws IOException {
        return JsonParser.parseString(readBody(ex)).getAsJsonObject();
    }

    // ------------------------------------------------------------------
    // client.quantum wiring
    // ------------------------------------------------------------------

    @Test
    void testQuantumNamespaceIsWired() {
        assertNotNull(client.quantum);
    }

    // ------------------------------------------------------------------
    // backends (GET /v1/quantum/backends)
    // ------------------------------------------------------------------

    @Test
    void testBackendsParses() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertEquals("/v1/quantum/backends", ex.getRequestURI().getPath());
            respondRawJson(ex, 200, "{"
                    + "\"backends\":["
                    + "{\"name\":\"local\",\"label\":\"Local Simulator\",\"type\":\"local\","
                    + "\"is_available\":true,\"cost_model\":{\"billing\":\"free\",\"description\":\"no charge\"}},"
                    + "{\"name\":\"braket\",\"label\":\"AWS Braket\",\"type\":\"qpu\","
                    + "\"is_available\":false,\"cost_model\":{\"billing\":\"paid\",\"description\":\"per shot\"}}"
                    + "],"
                    + "\"count\":2}");
        });

        QuantumBackendsResponse resp = client.quantum.backends();

        assertEquals(2, resp.count);
        assertEquals(2, resp.backends.size());
        assertEquals("local", resp.backends.get(0).name);
        assertEquals("Local Simulator", resp.backends.get(0).label);
        assertEquals("local", resp.backends.get(0).type);
        assertTrue(resp.backends.get(0).isAvailable);
        assertEquals("free", resp.backends.get(0).costModel.billing);
        assertEquals("no charge", resp.backends.get(0).costModel.description);
        assertEquals("braket", resp.backends.get(1).name);
        assertEquals("paid", resp.backends.get(1).costModel.billing);
    }

    // ------------------------------------------------------------------
    // submitCircuit (POST /v1/quantum/circuits)
    // ------------------------------------------------------------------

    @Test
    void testSubmitCircuitPathAndBodyAndCounts() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/quantum/circuits", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{"
                    + "\"job_id\":\"job_1\",\"status\":\"completed\",\"backend\":\"local\","
                    + "\"dt_reserved\":0,\"dt_consumed\":0,"
                    + "\"result\":{\"counts\":{\"00\":512,\"11\":512}}}");
        });

        QuantumCircuitRequest req = new QuantumCircuitRequest();
        req.backend = "local";
        req.numQubits = 2;
        QuantumGate h = new QuantumGate();
        h.type = "h";
        h.targets = List.of(0);
        QuantumGate cx = new QuantumGate();
        cx.type = "cx";
        cx.targets = List.of(0, 1);
        req.gates = List.of(h, cx);
        req.measurements = List.of();
        req.shots = 1024;
        req.seed = 0;

        QuantumCircuitResponse resp = client.quantum.submitCircuit(req);

        JsonObject body = capturedBody.get();
        assertEquals("local", body.get("backend").getAsString());
        assertEquals(2, body.get("num_qubits").getAsInt());
        assertEquals(2, body.getAsJsonArray("gates").size());
        JsonObject gate0 = body.getAsJsonArray("gates").get(0).getAsJsonObject();
        assertEquals("h", gate0.get("type").getAsString());
        assertEquals(0, gate0.getAsJsonArray("targets").get(0).getAsInt());
        JsonObject gate1 = body.getAsJsonArray("gates").get(1).getAsJsonObject();
        assertEquals("cx", gate1.get("type").getAsString());
        assertEquals(2, gate1.getAsJsonArray("targets").size());
        assertEquals(1024, body.get("shots").getAsInt());
        assertEquals(0, body.get("seed").getAsInt());
        assertEquals(0, body.getAsJsonArray("measurements").size());

        assertEquals("job_1", resp.jobId);
        assertEquals("completed", resp.status);
        assertEquals("local", resp.backend);
        assertEquals(0.0, resp.dtReserved, 0.0001);
        assertEquals(0.0, resp.dtConsumed, 0.0001);
        assertNotNull(resp.result);
        assertEquals(512, resp.result.counts.get("00").intValue());
        assertEquals(512, resp.result.counts.get("11").intValue());
    }

    // ------------------------------------------------------------------
    // getCircuit (GET /v1/quantum/circuits/{job_id})
    // ------------------------------------------------------------------

    @Test
    void testGetCircuit() throws IOException {
        setHandler(ex -> {
            assertEquals("GET", ex.getRequestMethod());
            assertTrue(ex.getRequestURI().getPath().endsWith("/job_7"));
            respondRawJson(ex, 200, "{"
                    + "\"id\":\"job_7\",\"backend_id\":\"local\",\"problem_type\":\"circuit\","
                    + "\"status\":\"completed\",\"shots\":1024,\"dt_reserved\":0,\"dt_consumed\":0,"
                    + "\"result\":{\"counts\":{\"00\":1024}},\"error_code\":null,"
                    + "\"created_at\":\"2026-12-30T10:00:00Z\",\"completed_at\":\"2026-12-30T10:00:02Z\"}");
        });

        QuantumCircuitJob job = client.quantum.getCircuit("job_7");

        assertEquals("job_7", job.id);
        assertEquals("local", job.backendId);
        assertEquals("circuit", job.problemType);
        assertEquals("completed", job.status);
        assertEquals(1024, job.shots);
        assertEquals(0.0, job.dtReserved, 0.0001);
        assertEquals(0.0, job.dtConsumed, 0.0001);
        assertEquals(1024, job.result.counts.get("00").intValue());
        assertNull(job.errorCode);
        assertEquals("2026-12-30T10:00:00Z", job.createdAt);
        assertEquals("2026-12-30T10:00:02Z", job.completedAt);
    }

    // ------------------------------------------------------------------
    // anneal (POST /v1/quantum/anneal)
    // ------------------------------------------------------------------

    @Test
    void testAnneal() throws IOException {
        AtomicReference<JsonObject> capturedBody = new AtomicReference<>();
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/quantum/anneal", ex.getRequestURI().getPath());
            capturedBody.set(readBodyAsJson(ex));
            respondRawJson(ex, 200, "{"
                    + "\"job_id\":\"anneal_1\",\"status\":\"completed\",\"backend\":\"local\","
                    + "\"dt_reserved\":0,\"dt_consumed\":0,"
                    + "\"result\":{\"counts\":{\"01\":1000}}}");
        });

        QuantumAnnealRequest req = new QuantumAnnealRequest();
        req.backend = "local";
        req.qubo = List.of(List.of(-1, 2), List.of(2, -1));
        req.p = 1;
        req.topK = 1;

        QuantumAnnealResponse resp = client.quantum.anneal(req);

        JsonObject body = capturedBody.get();
        assertEquals("local", body.get("backend").getAsString());
        assertEquals(2, body.getAsJsonArray("qubo").size());
        assertEquals(2, body.getAsJsonArray("qubo").get(0).getAsJsonArray().size());
        assertEquals(-1, body.getAsJsonArray("qubo").get(0).getAsJsonArray().get(0).getAsInt());
        assertEquals(1, body.get("p").getAsInt());
        assertEquals(1, body.get("top_k").getAsInt());

        assertEquals("anneal_1", resp.jobId);
        assertEquals("completed", resp.status);
        assertEquals(1000, resp.result.counts.get("01").intValue());
    }

    // ------------------------------------------------------------------
    // 422 error surfaces as ApiException with status 422
    // ------------------------------------------------------------------

    @Test
    void testMalformedGateSurfaces422() {
        setHandler(ex -> {
            assertEquals("POST", ex.getRequestMethod());
            assertEquals("/v1/quantum/circuits", ex.getRequestURI().getPath());
            respondRawJson(ex, 422, "{\"error\":{\"code\":\"invalid_parameters\"}}");
        });

        QuantumCircuitRequest req = new QuantumCircuitRequest();
        req.backend = "local";
        req.numQubits = 2;
        QuantumGate bad = new QuantumGate();
        bad.type = "zzz";
        bad.targets = List.of(0);
        req.gates = List.of(bad);
        req.shots = 1024;

        ApiException ex = assertThrows(ApiException.class, () -> client.quantum.submitCircuit(req));
        assertEquals(422, ex.getStatusCode());
    }
}
