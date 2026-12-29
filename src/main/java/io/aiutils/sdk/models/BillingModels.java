package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class BillingModels {

    public static class BillingPack {
        public String slug;
        public String name;
        @SerializedName("dt_amount")
        public int dtAmount;
        @SerializedName("bonus_dt")
        public int bonusDT;
        @SerializedName("total_dt")
        public int totalDT;
        @SerializedName("price_usd")
        public double priceUSD;
        @SerializedName("price_inr")
        public double priceINR;
        @SerializedName("gst_inr")
        public double gstINR;
        @SerializedName("total_inr")
        public double totalINR;
        @SerializedName("bonus_pct")
        public int bonusPct;
    }

    public static class PackListResponse {
        public List<BillingPack> packs;
    }

    public static class CheckoutResponse {
        @SerializedName("checkout_url")
        public String checkoutUrl;
        @SerializedName("order_id")
        public String orderId;
        @SerializedName("session_id")
        public String sessionId;
        @SerializedName("pack_slug")
        public String packSlug;
        @SerializedName("amount_inr")
        public double amountINR;
        @SerializedName("dt_amount")
        public int dtAmount;
    }

    /**
     * Result of POST /v1/billing/checkout/reconcile: re-verifies the caller's
     * recent pending orders and returns how many were checked, which completed,
     * and how much DT was credited.
     */
    public static class ReconcileResponse {
        public int checked;
        @SerializedName("dt_credited")
        public int dtCredited;
        public List<String> completed;
    }
}
