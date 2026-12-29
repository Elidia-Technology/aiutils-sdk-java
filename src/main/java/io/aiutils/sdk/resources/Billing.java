package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.BillingModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Billing {
    private final HttpTransport transport;

    public Billing(HttpTransport transport) {
        this.transport = transport;
    }

    public List<BillingPack> listPacks() {
        PackListResponse resp = transport.request("GET", "/v1/billing/packs", null,
                PackListResponse.class);
        return resp.packs;
    }

    public CheckoutResponse checkout(String packSlug) {
        Map<String, String> body = new HashMap<>();
        body.put("pack_slug", packSlug);
        return transport.request("POST", "/v1/billing/checkout", body, CheckoutResponse.class);
    }

    /**
     * Re-verify the caller's recent pending checkout orders (POST
     * /v1/billing/checkout/reconcile). Recovers a payment whose callback never
     * ran (e.g. a tab closed before the webhook landed). Idempotent. Takes no
     * body — the gateway re-checks the caller's last-7-days pending orders.
     */
    public ReconcileResponse reconcileCheckout() {
        return transport.request("POST", "/v1/billing/checkout/reconcile", null, ReconcileResponse.class);
    }

    public byte[] getInvoice(String transactionId) {
        return transport.requestBytes("GET", "/v1/billing/invoice/" + transactionId);
    }
}
