package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.ModelModels.*;

import java.util.HashMap;
import java.util.Map;

public class Models {
    private final HttpTransport transport;

    public Models(HttpTransport transport) {
        this.transport = transport;
    }

    public ModelListResponse list() {
        return list(null, null, null, 0, 0);
    }

    public ModelListResponse list(String category, String vendor, String search, int page, int pageSize) {
        StringBuilder path = new StringBuilder("/v1/models");
        String sep = "?";
        if (category != null && !category.isEmpty()) {
            path.append(sep).append("category=").append(category);
            sep = "&";
        }
        if (vendor != null && !vendor.isEmpty()) {
            path.append(sep).append("vendor=").append(vendor);
            sep = "&";
        }
        if (search != null && !search.isEmpty()) {
            path.append(sep).append("search=").append(search);
            sep = "&";
        }
        if (page > 0) {
            path.append(sep).append("page=").append(page);
            sep = "&";
        }
        if (pageSize > 0) {
            path.append(sep).append("page_size=").append(pageSize);
        }
        return transport.request("GET", path.toString(), null, ModelListResponse.class);
    }

    public ModelDetailResponse get(String modelId) {
        return transport.request("GET", "/v1/models/" + modelId, null, ModelDetailResponse.class);
    }

    public PricingEstimate pricing(String model, Map<String, Object> parameters) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("parameters", parameters != null ? parameters : new HashMap<>());
        return transport.request("POST", "/v1/pricing/estimate", body, PricingEstimate.class);
    }

    public ModelCatalogPricing getPricing(String modelId) {
        return transport.request("GET", "/v1/models/" + modelId + "/pricing", null, ModelCatalogPricing.class);
    }
}
