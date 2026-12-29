package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.internal.SseParser;
import io.aiutils.sdk.models.GenerationModels.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

public class Generations {
    private final HttpTransport transport;

    public Generations(HttpTransport transport) {
        this.transport = transport;
    }

    /**
     * Reports whether a generation status is still in progress. The gateway
     * vocabulary is "queued" / "running"; "processing" is the pre-E4 alias and
     * is accepted so a client polling an older gateway keeps working.
     */
    private static boolean isInflight(String status) {
        return "queued".equals(status) || "running".equals(status) || "processing".equals(status);
    }

    public GenerationResponse create(GenerationRequest request) {
        if (request.timeout <= 0) {
            request.timeout = 300;
        }
        GenerationResponse resp = transport.request("POST", "/v1/generations", request,
                GenerationResponse.class);

        if (request.waitForCompletion && isInflight(resp.status)) {
            long deadline = System.currentTimeMillis() + (long) request.timeout * 1000;
            while (System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return resp;
                }
                resp = get(resp.id);
                if (!isInflight(resp.status)) {
                    break;
                }
            }
        }

        return resp;
    }

    public GenerationResponse get(String id) {
        return transport.request("GET", "/v1/generations/" + id, null, GenerationResponse.class);
    }

    public GenerationStream stream(String id) {
        InputStream stream = transport.requestStream("GET", "/v1/generations/" + id + "/stream", null);
        return new GenerationStream(new SseParser(stream));
    }

    public static class GenerationStream implements AutoCloseable {
        private final SseParser parser;
        private final com.google.gson.Gson gson = new com.google.gson.Gson();
        private final com.google.gson.reflect.TypeToken<Map<String, Object>> mapType =
                new com.google.gson.reflect.TypeToken<Map<String, Object>>() {};

        GenerationStream(SseParser parser) {
            this.parser = parser;
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> next() throws IOException {
            SseParser.SseEvent event = parser.next();
            if (event == null || event.isDone()) {
                return null;
            }
            return gson.fromJson(event.getData(), mapType.getType());
        }

        @Override
        public void close() throws IOException {
            parser.close();
        }
    }
}
