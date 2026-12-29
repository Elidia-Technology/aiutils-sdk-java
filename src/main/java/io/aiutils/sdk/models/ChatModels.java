package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class ChatModels {

    public static class ChatMessage {
        public String role;
        public String content;

        public ChatMessage() {}

        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    public static class ChatRequest {
        public String model;
        public List<ChatMessage> messages;
        public Double temperature;
        @SerializedName("max_tokens")
        public Integer maxTokens;
        public Boolean stream;
        @SerializedName("top_p")
        public Double topP;
        /**
         * OpenAI JSON mode / structured output, e.g. {@code {"type":"json_object"}}.
         * Optional — only sent when set. Forwarded verbatim to OpenAI-compatible
         * providers; ignored by Anthropic (no native JSON mode).
         */
        @SerializedName("response_format")
        public Map<String, Object> responseFormat;
    }

    public static class ChatChoice {
        public int index;
        public ChatMessage message;
        @SerializedName("finish_reason")
        public String finishReason;
    }

    public static class ChatUsage {
        @SerializedName("prompt_tokens")
        public int promptTokens;
        @SerializedName("completion_tokens")
        public int completionTokens;
        @SerializedName("total_tokens")
        public int totalTokens;
        @SerializedName("dt_consumed")
        public double dtConsumed;
    }

    public static class ChatResponse {
        public String id;
        public String object;
        public long created;
        public String model;
        public String provider;
        public ChatUsage usage;
        public List<ChatChoice> choices;
    }

    public static class ChatStreamDelta {
        public String role;
        public String content;
    }

    public static class ChatStreamChoice {
        public int index;
        public ChatStreamDelta delta;
        @SerializedName("finish_reason")
        public String finishReason;
    }

    public static class ChatStreamChunk {
        public String id;
        public String object;
        public long created;
        public String model;
        public List<ChatStreamChoice> choices;
    }
}
