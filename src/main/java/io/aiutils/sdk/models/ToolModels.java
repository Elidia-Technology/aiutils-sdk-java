package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class ToolModels {

    public static class ToolInfo {
        public String slug;
        public String name;
        public String description;
    }

    public static class ToolGenre {
        public String slug;
        public String name;
        public String description;
        public List<ToolInfo> tools;
    }

    public static class ToolGenreListResponse {
        public List<ToolGenre> genres;
    }

    public static class ToolExecutionResult {
        public String status;
        @SerializedName("generation_id")
        public String generationId;
        public Map<String, Object> output;
        public String error;
    }
}
