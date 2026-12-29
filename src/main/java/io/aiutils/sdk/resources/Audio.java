package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.AudioModels.AudioTranscription;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class Audio {
    private final HttpTransport transport;

    public Audio(HttpTransport transport) {
        this.transport = transport;
    }

    /**
     * Transcribe an audio file to text (POST /v1/audio/transcriptions).
     *
     * <p>The gateway accepts a public https {@code audioUrl} or a base64
     * {@code data:} URI — never a local filesystem path. {@code language}
     * (BCP-47, max 16 chars) and {@code prompt} (hints the transcript) are
     * optional. {@code timeout} is the portal-side timeout in seconds
     * (gateway clamps it to 10..600, default 300).
     */
    public AudioTranscription transcribe(String model, String audioUrl,
                                         String language, String prompt, Integer timeout) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("audio_url", audioUrl);
        if (language != null && !language.isEmpty()) {
            body.put("language", language);
        }
        if (prompt != null && !prompt.isEmpty()) {
            body.put("prompt", prompt);
        }
        if (timeout != null) {
            body.put("timeout", timeout);
        }
        return transport.request("POST", "/v1/audio/transcriptions", body, AudioTranscription.class);
    }

    /**
     * Transcribe an audio file referenced by a public https URL or a base64
     * {@code data:} URI, using the gateway's default timeout.
     */
    public AudioTranscription transcribe(String model, String audioUrl) {
        return transcribe(model, audioUrl, null, null, null);
    }

    /**
     * Upload a local audio file and transcribe it to text.
     *
     * <p>Reads the file bytes, base64-encodes them into a {@code data:} URI and
     * passes it as {@code audio_url} — the gateway's supported way to send an
     * inline audio payload (the endpoint does not accept multipart form data).
     * The media type is inferred from the file extension (falls back to
     * {@code application/octet-stream}).
     *
     * @throws IOException if the file cannot be read
     */
    public AudioTranscription transcribeFile(String model, String filePath,
                                             String language, String prompt, Integer timeout) throws IOException {
        Path path = Path.of(filePath);
        byte[] bytes = java.nio.file.Files.readAllBytes(path);
        String base64 = Base64.getEncoder().encodeToString(bytes);
        String mime = mimeTypeFor(path.getFileName().toString());
        String dataUri = "data:" + mime + ";base64," + base64;
        return transcribe(model, dataUri, language, prompt, timeout);
    }

    /**
     * Upload a local audio file and transcribe it with the gateway's default
     * timeout.
     */
    public AudioTranscription transcribeFile(String model, String filePath) throws IOException {
        return transcribeFile(model, filePath, null, null, null);
    }

    private static String mimeTypeFor(String fileName) {
        String name = fileName.toLowerCase();
        if (name.endsWith(".mp3")) return "audio/mpeg";
        if (name.endsWith(".wav")) return "audio/wav";
        if (name.endsWith(".m4a")) return "audio/mp4";
        if (name.endsWith(".aac")) return "audio/aac";
        if (name.endsWith(".flac")) return "audio/flac";
        if (name.endsWith(".ogg")) return "audio/ogg";
        if (name.endsWith(".opus")) return "audio/opus";
        if (name.endsWith(".webm")) return "audio/webm";
        return "application/octet-stream";
    }
}
