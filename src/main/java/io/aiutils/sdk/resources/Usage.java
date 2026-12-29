package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.UsageModels.*;

import java.util.Map;

public class Usage {
    private final HttpTransport transport;

    public Usage(HttpTransport transport) {
        this.transport = transport;
    }

    public UsageRequestList requests(int limit, String model, String status, String after) {
        StringBuilder path = new StringBuilder("/v1/usage/requests");
        String sep = "?";
        if (limit > 0) {
            path.append(sep).append("limit=").append(limit);
            sep = "&";
        }
        if (model != null && !model.isEmpty()) {
            path.append(sep).append("model=").append(model);
            sep = "&";
        }
        if (status != null && !status.isEmpty()) {
            path.append(sep).append("status=").append(status);
            sep = "&";
        }
        if (after != null && !after.isEmpty()) {
            path.append(sep).append("after=").append(after);
        }
        return transport.request("GET", path.toString(), null, UsageRequestList.class);
    }

    public KeyUsageReport byKey(int days) {
        if (days <= 0) days = 30;
        return transport.request("GET", "/v1/usage/by-key?days=" + days, null, KeyUsageReport.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> analyticsDaily(int days) {
        if (days <= 0) days = 30;
        return transport.request("GET", "/v1/usage/analytics/daily?days=" + days, null, Map.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> analyticsByModel(int days) {
        if (days <= 0) days = 30;
        return transport.request("GET", "/v1/usage/analytics/by-model?days=" + days, null, Map.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> analyticsByProvider(int days) {
        if (days <= 0) days = 30;
        return transport.request("GET", "/v1/usage/analytics/by-provider?days=" + days, null, Map.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> analyticsTopEndpoints(int days, int limit) {
        if (days <= 0) days = 30;
        if (limit <= 0) limit = 10;
        return transport.request("GET",
                "/v1/usage/analytics/top-endpoints?days=" + days + "&limit=" + limit, null, Map.class);
    }
}
