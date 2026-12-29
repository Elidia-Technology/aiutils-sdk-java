package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.BatchModels.*;

import java.util.List;

public class Batch {
    private final HttpTransport transport;

    public Batch(HttpTransport transport) {
        this.transport = transport;
    }

    public BatchResponse create(List<BatchRequestItem> requests) {
        BatchRequest body = new BatchRequest();
        body.requests = requests;
        return transport.request("POST", "/v1/batch", body, BatchResponse.class);
    }

    public BatchResponse status(String batchId) {
        return transport.request("GET", "/v1/batch/" + batchId, null, BatchResponse.class);
    }
}
