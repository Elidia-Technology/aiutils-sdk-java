package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.WebhookModels.*;

import java.util.ArrayList;
import java.util.List;

public class Webhooks {
    private final HttpTransport transport;

    public Webhooks(HttpTransport transport) {
        this.transport = transport;
    }

    public WebhookConfig getConfig() {
        return transport.request("GET", "/v1/webhooks/config", null, WebhookConfig.class);
    }

    public WebhookConfig setConfig(SetWebhookRequest request) {
        return transport.request("POST", "/v1/webhooks/config", request, WebhookConfig.class);
    }

    public void deleteConfig() {
        transport.request("DELETE", "/v1/webhooks/config", null, null);
    }

    public WebhookDeliveryList listDeliveries(int limit, String after) {
        StringBuilder path = new StringBuilder("/v1/webhooks/deliveries");
        String sep = "?";
        if (limit > 0) {
            path.append(sep).append("limit=").append(limit);
            sep = "&";
        }
        if (after != null && !after.isEmpty()) {
            path.append(sep).append("after=").append(after);
        }
        return transport.request("GET", path.toString(), null, WebhookDeliveryList.class);
    }

    public WebhookDeliveryList listDeliveriesAutoPaginate(int limit) {
        List<WebhookDelivery> all = new ArrayList<>();
        String after = null;
        while (true) {
            WebhookDeliveryList page = listDeliveries(limit, after);
            all.addAll(page.deliveries);
            if (!page.hasMore || page.deliveries.isEmpty()) {
                break;
            }
            after = page.deliveries.get(page.deliveries.size() - 1).createdAt;
        }
        WebhookDeliveryList result = new WebhookDeliveryList();
        result.deliveries = all;
        result.hasMore = false;
        return result;
    }
}
