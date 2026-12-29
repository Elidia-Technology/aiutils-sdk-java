package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.ImageModels.*;

public class Images {
    private final HttpTransport transport;

    public Images(HttpTransport transport) {
        this.transport = transport;
    }

    public ImageResponse generate(ImageRequest request) {
        return transport.request("POST", "/v1/images/generations", request, ImageResponse.class);
    }
}
