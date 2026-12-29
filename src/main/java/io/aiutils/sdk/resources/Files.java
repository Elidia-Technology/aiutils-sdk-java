package io.aiutils.sdk.resources;

import com.google.gson.Gson;
import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.FileModels.*;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Files {
    private final HttpTransport transport;

    public Files(HttpTransport transport) {
        this.transport = transport;
    }

    public List<FileObject> list() {
        FileListResponse resp = transport.request("GET", "/v1/files", null,
                FileListResponse.class);
        if (resp.files != null && !resp.files.isEmpty()) {
            return resp.files;
        }
        return resp.data != null ? resp.data : List.of();
    }

    /** Research decks this account has published, newest first (server default of 50). */
    public List<Map<String, Object>> artifacts() {
        return artifacts(50);
    }

    /** Research decks this account has published, newest first. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> artifacts(int limit) {
        Map<String, Object> resp = transport.request(
                "GET", "/v1/artifacts?limit=" + limit, null, Map.class);
        if (resp != null && resp.get("artifacts") instanceof List) {
            return (List<Map<String, Object>>) resp.get("artifacts");
        }
        return List.of();
    }

    public FileObject upload(String filePath, String purpose) throws IOException {
        Path path = Path.of(filePath);
        String boundary = UUID.randomUUID().toString();
        String fileName = path.getFileName().toString();
        byte[] fileBytes = java.nio.file.Files.readAllBytes(path);

        String prefix = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n";
        String middle = "\r\n--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"purpose\"\r\n\r\n"
                + purpose;
        String suffix = "\r\n--" + boundary + "--\r\n";

        byte[] prefixBytes = prefix.getBytes(StandardCharsets.UTF_8);
        byte[] middleBytes = middle.getBytes(StandardCharsets.UTF_8);
        byte[] suffixBytes = suffix.getBytes(StandardCharsets.UTF_8);

        byte[] body = new byte[prefixBytes.length + fileBytes.length + middleBytes.length + suffixBytes.length];
        System.arraycopy(prefixBytes, 0, body, 0, prefixBytes.length);
        System.arraycopy(fileBytes, 0, body, prefixBytes.length, fileBytes.length);
        System.arraycopy(middleBytes, 0, body, prefixBytes.length + fileBytes.length, middleBytes.length);
        System.arraycopy(suffixBytes, 0, body, prefixBytes.length + fileBytes.length + middleBytes.length,
                suffixBytes.length);

        String contentType = "multipart/form-data; boundary=" + boundary;
        HttpResponse<InputStream> resp = transport.requestMultipart("/v1/files",
                HttpRequest.BodyPublishers.ofByteArray(body), contentType);

        try (InputStream is = resp.body()) {
            String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return new Gson().fromJson(json, FileObject.class);
        }
    }

    /** Full record for one file (GET /v1/files/{id}). Owner-scoped. */
    public FileMetadata metadata(String fileId) {
        return transport.request("GET", "/v1/files/" + fileId, null, FileMetadata.class);
    }

    /**
     * A file's ORIGINAL bytes. Decryption and decompression happen server-side
     * and the checksum is verified before the bytes are returned, so the
     * result is byte-identical to what was uploaded.
     */
    public byte[] download(String fileId) {
        return transport.requestBytes("GET", "/v1/files/" + fileId + "/content");
    }

    /** Deletes a file and releases any vault space it held. */
    public boolean delete(String fileId) {
        Map<String, Object> resp = transport.request(
                "DELETE", "/v1/files/" + fileId, null, Map.class);
        return Boolean.TRUE.equals(resp.get("deleted"));
    }
}
