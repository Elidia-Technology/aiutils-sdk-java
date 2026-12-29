package io.aiutils.sdk.models;

import java.util.List;

public class ImageModels {

    public static class ImageData {
        public String url;
    }

    public static class ImageRequest {
        public String model;
        public String prompt;
        public Integer n;
        public String size;
    }

    public static class ImageResponse {
        public long created;
        public List<ImageData> data;
    }
}
