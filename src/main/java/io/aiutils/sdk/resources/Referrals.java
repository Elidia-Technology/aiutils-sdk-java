package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.ReferralModels.*;

import java.util.HashMap;
import java.util.Map;

public class Referrals {
    private final HttpTransport transport;

    public Referrals(HttpTransport transport) {
        this.transport = transport;
    }

    public ReferralStatus status() {
        return transport.request("GET", "/v1/referrals", null, ReferralStatus.class);
    }

    public ReferralEnrollResult enroll() {
        return transport.request("POST", "/v1/referrals/enroll", null, ReferralEnrollResult.class);
    }

    public ReferralClaimResult claim(String referralCode) {
        Map<String, String> body = new HashMap<>();
        body.put("referral_code", referralCode);
        return transport.request("POST", "/v1/referrals/claim", body, ReferralClaimResult.class);
    }
}
