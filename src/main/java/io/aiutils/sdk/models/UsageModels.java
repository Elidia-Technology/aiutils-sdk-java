package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class UsageModels {

    public static class UsageRequestEntry {
        public String id;
        public String model;
        public String endpoint;
        public int status;
        @SerializedName("dt_consumed")
        public double dtConsumed;
        @SerializedName("tokens_input")
        public int tokensInput;
        @SerializedName("tokens_output")
        public int tokensOutput;
        @SerializedName("latency_ms")
        public int latencyMs;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("error_type")
        public String errorType;
    }

    public static class UsageRequestList {
        public List<UsageRequestEntry> requests;
        @SerializedName("has_more")
        public boolean hasMore;
    }

    public static class KeyUsage {
        @SerializedName("key_id")
        public String keyId;
        public String prefix;
        @SerializedName("request_count")
        public int requestCount;
        @SerializedName("dt_consumed")
        public double dtConsumed;
        @SerializedName("tokens_total")
        public int tokensTotal;
        public int errors;
        @SerializedName("last_used")
        public String lastUsed;
    }

    public static class KeyUsageReport {
        public List<KeyUsage> keys;
        @SerializedName("period_days")
        public int periodDays;
    }
}
