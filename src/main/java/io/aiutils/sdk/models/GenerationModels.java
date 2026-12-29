package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class GenerationModels {

    public static class GenerationRequest {
        public String model;
        public Map<String, Object> parameters;
        @SerializedName("wait_for_completion")
        public boolean waitForCompletion;
        public int timeout;
        @SerializedName("webhook_url")
        public String webhookUrl;
    }

    /** Machine-readable failure reason. {@code code} is a closed set:
     *  provider_error, timeout, cancelled, not_found, invalid_request, internal. */
    public static class GenerationError {
        public String code;
        public String message;
    }

    public static class GenerationResponse {
        public String id;
        public String status;
        public String model;
        public Map<String, Object> output;
        @SerializedName("download_urls")
        public List<String> downloadUrls;
        @SerializedName("dt_consumed")
        public Double dtConsumed;
        @SerializedName("dt_reserved")
        public Double dtReserved;
        public GenerationError error;
        @SerializedName("webhook_url")
        public String webhookUrl;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("completed_at")
        public String completedAt;
        public int progress;
        public String step;
    }
}
