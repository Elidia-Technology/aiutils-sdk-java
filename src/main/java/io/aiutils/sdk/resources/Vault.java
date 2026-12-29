package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.VaultModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Vault {
    /** Mirrors the server's ck_developer_vaults_tier constraint, so a typo fails here. */
    private static final List<String> VALID_TIERS = List.of("vault_15", "vault_50", "vault_500");

    private final HttpTransport transport;

    public Vault(HttpTransport transport) {
        this.transport = transport;
    }

    /** The purchasable tiers, their capacities and monthly prices. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> tiers() {
        Map<String, Object> resp = transport.request("GET", "/v1/vault/tiers", null, Map.class);
        if (resp != null && resp.get("tiers") instanceof List) {
            return (List<Map<String, Object>>) resp.get("tiers");
        }
        return List.of();
    }

    /**
     * This account's vault, or null when there is no subscription.
     * The record carries {@code bytes_used} and {@code bytes_available}.
     */
    public VaultModel get() {
        VaultResponse resp = transport.request("GET", "/v1/vault", null, VaultResponse.class);
        return resp != null ? resp.vault : null;
    }

    /** Start a vault subscription, or reactivate a read-only one. */
    public VaultModel subscribe(String tier) {
        validateTier(tier);
        Map<String, Object> body = new HashMap<>();
        body.put("tier", tier);
        return transport.request("POST", "/v1/vault", body, VaultModel.class);
    }

    /** Move to a different tier. Upgrades are prorated; downgrades never delete. */
    public VaultModel changeTier(String tier) {
        validateTier(tier);
        Map<String, Object> body = new HashMap<>();
        body.put("tier", tier);
        return transport.request("PATCH", "/v1/vault", body, VaultModel.class);
    }

    /** Stop the subscription renewing. Files are never deleted by this. */
    public void cancel() {
        transport.request("DELETE", "/v1/vault", null, Void.class);
    }

    /** Undo a cancellation that has not taken effect yet. */
    public VaultModel resume() {
        return transport.request("POST", "/v1/vault/resume", null, VaultModel.class);
    }

    /** The billing audit trail — every DT movement against this vault. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> charges(int limit) {
        Map<String, Object> resp = transport.request(
                "GET", "/v1/vault/charges?limit=" + limit, null, Map.class);
        if (resp != null && resp.get("charges") instanceof List) {
            return (List<Map<String, Object>>) resp.get("charges");
        }
        return List.of();
    }

    private static void validateTier(String tier) {
        if (tier == null || !VALID_TIERS.contains(tier)) {
            throw new IllegalArgumentException(
                    "tier must be one of " + VALID_TIERS + ", got " + tier);
        }
    }
}
