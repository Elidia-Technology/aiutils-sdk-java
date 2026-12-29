package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.EmbeddingModels.*;

public class Embeddings {
    private final HttpTransport transport;

    public Embeddings(HttpTransport transport) {
        this.transport = transport;
    }

    public EmbeddingResponse create(EmbeddingRequest request) {
        return transport.request("POST", "/v1/embeddings", request, EmbeddingResponse.class);
    }
}
