package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.ModelModels.PricingEstimate;
import io.aiutils.sdk.models.WalletModels.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Wallet {
    private final HttpTransport transport;

    public Wallet(HttpTransport transport) {
        this.transport = transport;
    }

    public WalletBalance balance() {
        return transport.request("GET", "/v1/wallet/balance", null, WalletBalance.class);
    }

    public TransactionList transactions(int limit, String after) {
        StringBuilder path = new StringBuilder("/v1/wallet/transactions");
        String sep = "?";
        if (limit > 0) {
            path.append(sep).append("limit=").append(limit);
            sep = "&";
        }
        if (after != null && !after.isEmpty()) {
            path.append(sep).append("after=").append(after);
        }
        return transport.request("GET", path.toString(), null, TransactionList.class);
    }

    public TransactionList transactionsAutoPaginate(int limit) {
        List<Transaction> all = new ArrayList<>();
        String after = null;
        while (true) {
            TransactionList page = transactions(limit, after);
            all.addAll(page.transactions);
            if (!page.hasMore || page.transactions.isEmpty()) {
                break;
            }
            after = page.transactions.get(page.transactions.size() - 1).createdAt;
        }
        TransactionList result = new TransactionList();
        result.transactions = all;
        result.hasMore = false;
        return result;
    }

    public void setAlertThreshold(int thresholdDT) {
        Map<String, Object> body = new HashMap<>();
        body.put("threshold_dt", thresholdDT);
        transport.request("POST", "/v1/wallet/alert-threshold", body, Map.class);
    }

    public PricingEstimate estimateCost(String model, Map<String, Object> parameters) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("parameters", parameters != null ? parameters : new HashMap<>());
        return transport.request("POST", "/v1/pricing/estimate", body, PricingEstimate.class);
    }
}
