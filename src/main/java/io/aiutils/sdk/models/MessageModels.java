package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * Models for the Anthropic Messages surface (POST /v1/messages and
 * POST /v1/messages/stream).
 *
 * <p>Mirrors the gateway contract: a request carries {@code model} (required),
 * {@code max_tokens} (required), {@code messages} (role + content), and optional
 * {@code system}, {@code temperature}, {@code top_p}, {@code top_k} and
 * {@code stop_sequences}. The non-stream response is an Anthropic Message object;
 * the stream yields a sequence of typed SSE events.
 */
public class MessageModels {

    /**
     * A content block ({@code {"type":"text","text":...}}). Used both in the
     * request (array form of {@code messages[].content}) and in the response /
     * {@code content_block_start} event.
     */
    public static class MessageContent {
        public String type;
        public String text;

        public MessageContent() {}

        public MessageContent(String type, String text) {
            this.type = type;
            this.text = text;
        }
    }

    /**
     * A message in the request. {@code content} is either a plain string
     * (most common) or a list of {@link MessageContent} blocks.
     */
    public static class Message {
        public String role;
        public Object content;

        public Message() {}

        public Message(String role, Object content) {
            this.role = role;
            this.content = content;
        }
    }

    /** Request body for POST /v1/messages and POST /v1/messages/stream. */
    public static class MessageRequest {
        public String model;
        @SerializedName("max_tokens")
        public Integer maxTokens;
        public List<Message> messages;
        public String system;
        public Double temperature;
        @SerializedName("top_p")
        public Double topP;
        @SerializedName("top_k")
        public Integer topK;
        @SerializedName("stop_sequences")
        public List<String> stopSequences;
        public Boolean stream;
    }

    /** Token usage carried by a Message and by the {@code message_delta} event. */
    public static class MessageUsage {
        @SerializedName("input_tokens")
        public Integer inputTokens;
        @SerializedName("output_tokens")
        public Integer outputTokens;
    }

    /**
     * The non-stream Anthropic Message object returned by POST /v1/messages.
     */
    public static class MessageResponse {
        public String id;
        public String type;
        public String role;
        public String model;
        public List<MessageContent> content;
        @SerializedName("stop_reason")
        public String stopReason;
        @SerializedName("stop_sequence")
        public String stopSequence;
        public MessageUsage usage;
    }

    /**
     * The delta payload of {@code content_block_delta} and {@code message_delta}
     * events. For a text delta {@code type} is {@code "text_delta"} and
     * {@code text} carries the incremental text; for a message delta
     * {@code stopReason} / {@code stopSequence} are set instead.
     */
    public static class MessageDelta {
        public String type;
        public String text;
        @SerializedName("stop_reason")
        public String stopReason;
        @SerializedName("stop_sequence")
        public String stopSequence;
    }

    /**
     * A single SSE event from POST /v1/messages/stream. Only the fields relevant
     * to the event's {@code type} are populated; the rest are null. Event names in
     * order: {@code message_start}, {@code content_block_start}, zero-or-more
     * {@code content_block_delta}, {@code content_block_stop}, {@code message_delta},
     * {@code message_stop}.
     */
    public static class MessageStreamEvent {
        public String type;
        public Integer index;
        public MessageResponse message;
        @SerializedName("content_block")
        public MessageContent contentBlock;
        public MessageDelta delta;
        public MessageUsage usage;
    }
}
