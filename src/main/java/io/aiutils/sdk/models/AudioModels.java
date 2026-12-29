package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;

public class AudioModels {

    /**
     * Result of POST /v1/audio/transcriptions (speech-to-text).
     *
     * <p>Mirrors the gateway response: {@code id}, {@code object}, {@code text},
     * {@code model}, {@code dt_consumed} and {@code created_at}.
     */
    public static class AudioTranscription {
        public String id;
        public String object;
        public String text;
        public String model;
        @SerializedName("dt_consumed")
        public double dtConsumed;
        @SerializedName("created_at")
        public double createdAt;
    }
}
