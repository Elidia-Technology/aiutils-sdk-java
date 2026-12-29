package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class EmbeddingModels {

    public static class EmbeddingData {
        public String object;
        public int index;
        public List<Double> embedding;
    }

    public static class EmbeddingUsage {
        @SerializedName("prompt_tokens")
        public int promptTokens;
        @SerializedName("total_tokens")
        public int totalTokens;
    }

    public static class EmbeddingRequest {
        public String model;
        public Object input;
        @SerializedName("encoding_format")
        public String encodingFormat;
    }

    public static class EmbeddingResponse {
        public String object;
        public List<EmbeddingData> data;
        public String model;
        public EmbeddingUsage usage;
    }
}
