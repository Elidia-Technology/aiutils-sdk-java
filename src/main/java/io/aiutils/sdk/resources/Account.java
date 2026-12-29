package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.AccountModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Account {
    private final HttpTransport transport;

    public Account(HttpTransport transport) {
        this.transport = transport;
    }

    /** The account behind this API key: id, display name, type and status. */
    public AccountModel me() {
        return transport.request("GET", "/v1/account", null, AccountModel.class);
    }

    /** The signed-in user's profile mirror, as the portal knows them. Every field is nullable. */
    public AccountProfile profile() {
        return transport.request("GET", "/v1/account/profile", null, AccountProfile.class);
    }

    /**
     * This account's audit trail, newest first. Entries are keyed on
     * {@code id}, {@code action}, {@code resource_type}, {@code resource_id},
     * {@code changes}, {@code created_at} and actor fields.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> audit(String resourceType, String action, int limit) {
        StringBuilder path = new StringBuilder("/v1/audit");
        String sep = "?";
        if (limit > 0) {
            path.append(sep).append("limit=").append(limit);
            sep = "&";
        }
        if (resourceType != null && !resourceType.isEmpty()) {
            path.append(sep).append("resource_type=").append(resourceType);
            sep = "&";
        }
        if (action != null && !action.isEmpty()) {
            path.append(sep).append("action=").append(action);
        }
        Map<String, Object> resp = transport.request("GET", path.toString(), null, Map.class);
        if (resp != null && resp.get("entries") instanceof List) {
            return (List<Map<String, Object>>) resp.get("entries");
        }
        return List.of();
    }

    /** This account's notifications, newest first. */
    public NotificationList notifications(boolean unreadOnly, int limit) {
        StringBuilder path = new StringBuilder("/v1/notifications?limit=").append(limit);
        if (unreadOnly) {
            path.append("&unread_only=true");
        }
        return transport.request("GET", path.toString(), null, NotificationList.class);
    }

    /** Mark one notification read, or all of them. Returns how many changed. */
    @SuppressWarnings("unchecked")
    public int markNotificationsRead(String notificationId) {
        Map<String, Object> body = new HashMap<>();
        if (notificationId != null && !notificationId.isEmpty()) {
            body.put("notification_id", notificationId);
        }
        Map<String, Object> resp = transport.request("POST", "/v1/notifications/read", body, Map.class);
        if (resp != null && resp.get("marked") instanceof Number) {
            return ((Number) resp.get("marked")).intValue();
        }
        return 0;
    }

    /**
     * A human-readable label for the signed-in account: the display name when
     * one is set, otherwise a short form of the account id.
     */
    public String displayLabel() {
        AccountModel account = me();
        if (account != null && account.displayName != null && !account.displayName.trim().isEmpty()) {
            return account.displayName;
        }
        String identifier = account != null && account.id != null ? account.id : "";
        if (identifier.isEmpty()) {
            return "Account";
        }
        return "Account " + identifier.substring(0, Math.min(8, identifier.length()));
    }
}
