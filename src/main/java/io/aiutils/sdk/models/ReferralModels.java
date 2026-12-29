package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ReferralModels {

    public static class ReferredDev {
        @SerializedName("developer_id")
        public String developerId;
        @SerializedName("claimed_at")
        public String claimedAt;
    }

    public static class ReferralStatus {
        @SerializedName("referral_code")
        public String referralCode;
        @SerializedName("referral_url")
        public String referralUrl;
        @SerializedName("reward_dt")
        public int rewardDT;
        @SerializedName("total_referrals")
        public int totalReferrals;
        @SerializedName("total_earned_dt")
        public int totalEarnedDT;
        @SerializedName("referred_developers")
        public List<ReferredDev> referredDevelopers;
    }

    public static class ReferralEnrollResult {
        public String status;
        @SerializedName("referral_code")
        public String referralCode;
        @SerializedName("referral_url")
        public String referralUrl;
    }

    public static class ReferralClaimResult {
        public String status;
        @SerializedName("reward_dt")
        public int rewardDT;
        @SerializedName("referral_code")
        public String referralCode;
        public String message;
    }
}
