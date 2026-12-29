package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class WalletModels {

    public static class WalletBalance {
        @SerializedName("balance_dt")
        public double balanceDT;
        @SerializedName("subscription_dt")
        public double subscriptionDT;
        @SerializedName("payg_dt")
        public double paygDT;
        @SerializedName("daily_dt_limit")
        public Double dailyDTLimit;
        @SerializedName("daily_dt_used")
        public double dailyDTUsed;
        @SerializedName("lifetime_earned_dt")
        public double lifetimeEarned;
        @SerializedName("lifetime_spent_dt")
        public double lifetimeSpent;
    }

    public static class Transaction {
        public String id;
        @SerializedName("amount_dt")
        public double amountDT;
        @SerializedName("balance_after_dt")
        public double balanceAfter;
        public String type;
        public String description;
        @SerializedName("reference_id")
        public String referenceId;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class TransactionList {
        public List<Transaction> transactions;
        @SerializedName("has_more")
        public boolean hasMore;
    }
}
