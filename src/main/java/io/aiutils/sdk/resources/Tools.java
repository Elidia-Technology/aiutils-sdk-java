package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.ToolModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Tools {
    private final HttpTransport transport;

    public Tools(HttpTransport transport) {
        this.transport = transport;
    }

    public List<ToolGenre> genres() {
        ToolGenreListResponse resp = transport.request("GET", "/v1/tools/genres", null,
                ToolGenreListResponse.class);
        return resp.genres;
    }

    public ToolExecutionResult execute(String toolSlug, Map<String, Object> inputs) {
        Map<String, Object> body = new HashMap<>();
        body.put("inputs", inputs != null ? inputs : new HashMap<>());
        return transport.request("POST", "/v1/tools/" + toolSlug + "/execute", body,
                ToolExecutionResult.class);
    }
}
