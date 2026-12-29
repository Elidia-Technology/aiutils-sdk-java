package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class FileModels {

    public static class FileObject {
        public String id;
        public String filename;
        public String purpose;
        public long bytes;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class FileListResponse {
        public List<FileObject> files;
        public List<FileObject> data;
    }

    /** Full record for one file (GET /v1/files/{id}). */
    public static class FileMetadata {
        public String id;
        public String filename;
        @SerializedName("content_type")
        public String contentType;
        @SerializedName("bytes_stored")
        public long bytesStored;
        @SerializedName("bytes_original")
        public long bytesOriginal;
        public String compression;
        @SerializedName("checksum_sha256")
        public String checksumSha256;
        public boolean encrypted;
        /** Unix seconds; null when the file is kept indefinitely (vaulted). */
        @SerializedName("created_at")
        public Long createdAt;
        @SerializedName("expires_at")
        public Long expiresAt;
        public boolean vaulted;
        @SerializedName("project_id")
        public String projectId;
        @SerializedName("uploaded_by_key_id")
        public String uploadedByKeyId;
        public String purpose;
    }
}
