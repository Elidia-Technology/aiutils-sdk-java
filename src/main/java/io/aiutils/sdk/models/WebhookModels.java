package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class WebhookModels {

    public static class WebhookConfig {
        public String url;
        public List<String> events;
        public String secret;
        @SerializedName("is_active")
        public boolean isActive;
    }

    public static class SetWebhookRequest {
        public String url;
        public List<String> events;
        public String secret;
    }

    public static class WebhookDelivery {
        public String id;
        public String event;
        public String url;
        public String status;
        @SerializedName("response_code")
        public Integer responseCode;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("generation_id")
        public String generationId;
    }

    public static class WebhookDeliveryList {
        public List<WebhookDelivery> deliveries;
        @SerializedName("has_more")
        public boolean hasMore;
    }
}
