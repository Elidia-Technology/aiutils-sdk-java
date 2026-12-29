package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class BatchModels {

    public static class BatchRequestItem {
        public String method;
        public String path;
        public Map<String, Object> body;
    }

    public static class BatchResultItem {
        public int status;
        public Map<String, Object> body;
    }

    public static class BatchRequest {
        public List<BatchRequestItem> requests;
    }

    public static class BatchResponse {
        @SerializedName("batch_id")
        public String batchId;
        public String status;
        public List<BatchResultItem> results;
        @SerializedName("created_at")
        public String createdAt;
    }
}
