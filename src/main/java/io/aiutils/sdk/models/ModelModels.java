package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class ModelModels {

    public static class ModelPricing {
        public Double credits;
        @SerializedName("dt_cost")
        public Double dtCost;
        public String unit;
        public String detail;
        public boolean free;
    }

    public static class ModelCapabilities {
        public boolean vision;
        public boolean streaming;
        public boolean free;
    }

    public static class ModelInfo {
        public String id;
        public String source;
        public String vendor;
        public String name;
        public String label;
        public String modality;
        public String category;
        public String description;
        @SerializedName("thumbnail_url")
        public String thumbnailUrl;
        public ModelPricing pricing;
        public ModelCapabilities capabilities;
        @SerializedName("is_async")
        public boolean isAsync;
    }

    public static class ModelListResponse {
        public List<ModelInfo> models;
        public int total;
        public int page;
        @SerializedName("page_size")
        public int pageSize;
    }

    public static class ModelDetailResponse {
        public ModelInfo model;
        @SerializedName("input_schema")
        public Map<String, Object> inputSchema;
        @SerializedName("output_schema")
        public Map<String, Object> outputSchema;
    }

    public static class PricingEstimate {
        public String model;
        @SerializedName("estimated_dt")
        public double estimatedDT;
        @SerializedName("estimated_usd")
        public double estimatedUS;
        public String unit;
        public PricingBreakdown breakdown;
    }

    public static class PricingBreakdown {
        @SerializedName("provider_cost_usd")
        public double providerCostUSD;
        @SerializedName("platform_fee_usd")
        public double platformFeeUSD;
        @SerializedName("platform_fee_pct")
        public double platformFeePct;
    }

    public static class ModelCatalogPricing {
        @SerializedName("model_id")
        public String modelId;
        public ModelPricing pricing;
        @SerializedName("usd_to_dt")
        public double usdToDt;
    }
}
