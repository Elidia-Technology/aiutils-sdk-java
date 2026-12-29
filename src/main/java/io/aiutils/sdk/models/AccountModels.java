package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class AccountModels {

    /** The account behind an API key (GET /v1/account). */
    public static class AccountModel {
        public String id;
        @SerializedName("portal_user_id")
        public Long portalUserId;
        @SerializedName("display_name")
        public String displayName;
        @SerializedName("avatar_url")
        public String avatarUrl;
        @SerializedName("account_type")
        public String accountType;
        @SerializedName("is_sandbox")
        public Boolean isSandbox;
        @SerializedName("is_verified_developer")
        public Boolean isVerifiedDeveloper;
        public String status;
        @SerializedName("created_at")
        public String createdAt;
        /** Null when a display name is set; otherwise a plain-language hint. */
        public String note;
    }

    /** The signed-in user's profile mirror (GET /v1/account/profile). Every field is nullable. */
    public static class AccountProfile {
        public String id;
        @SerializedName("portal_user_id")
        public Long portalUserId;
        public String email;
        public String phone;
        @SerializedName("full_name")
        public String fullName;
        @SerializedName("avatar_url")
        public String avatarUrl;
        public String bio;
        public String country;
        public String state;
        public String city;
        @SerializedName("account_type")
        public String accountType;
        @SerializedName("is_sandbox")
        public Boolean isSandbox;
        @SerializedName("is_verified_developer")
        public Boolean isVerifiedDeveloper;
        public String status;
        @SerializedName("profile_synced_at")
        public String profileSyncedAt;
        @SerializedName("created_at")
        public String createdAt;
    }

    /** One notification item (GET /v1/notifications). */
    public static class NotificationItem {
        public String id;
        public String type;
        public String title;
        public String body;
        @SerializedName("is_read")
        public Boolean isRead;
        @SerializedName("action_url")
        public String actionUrl;
        @SerializedName("created_at")
        public String createdAt;
    }

    /** Notification listing envelope: count, unread badge count and items. */
    public static class NotificationList {
        public int count;
        public int unread;
        public List<NotificationItem> items;
    }
}
