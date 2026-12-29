package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;

public class VaultModels {

    /**
     * The account's vault, or the result of a vault write.
     *
     * <p>GET /v1/vault returns the stored vault under the {@code vault} key of an
     * envelope; subscribe/change_tier/resume return a flat result. The fields are
     * a union of both shapes: the read record carries {@code id},
     * {@code bytes_used} and {@code bytes_available}; the writes carry
     * {@code vault_id}, {@code reason}, {@code change}, {@code dt_charged} and so
     * on. Gson simply leaves the fields absent from a given response null.
     */
    public static class VaultModel {
        /** Read shape (GET /v1/vault). */
        public String id;
        /** Write shape (subscribe/change_tier/resume/cancel). */
        @SerializedName("vault_id")
        public String vaultId;
        public String tier;
        public String status;
        @SerializedName("capacity_bytes")
        public Long capacityBytes;
        @SerializedName("monthly_dt")
        public Integer monthlyDT;
        @SerializedName("bytes_used")
        public Long bytesUsed;
        @SerializedName("bytes_available")
        public Long bytesAvailable;
        @SerializedName("cancel_at_period_end")
        public Boolean cancelAtPeriodEnd;
        @SerializedName("current_period_start")
        public String currentPeriodStart;
        @SerializedName("current_period_end")
        public String currentPeriodEnd;
        @SerializedName("previous_tier")
        public String previousTier;
        public String reason;
        public String change;
        @SerializedName("dt_charged")
        public Integer dtCharged;
        public String note;
    }

    /** GET /v1/vault always returns this envelope, even when there is no vault. */
    public static class VaultResponse {
        /** Null when the account has no vault subscription. */
        public VaultModel vault;
        public String note;
    }
}
