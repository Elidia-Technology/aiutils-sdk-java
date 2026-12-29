package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class TeamModels {

    public static class TeamMember {
        @SerializedName("developer_id")
        public String developerId;
        public String role;
        @SerializedName("joined_at")
        public String joinedAt;
    }

    public static class Team {
        public String id;
        public String name;
        @SerializedName("owner_id")
        public String ownerId;
        public List<TeamMember> members;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class TeamListResponse {
        public List<Team> teams;
    }

    public static class TeamKey {
        @SerializedName("key_id")
        public String keyId;
        public String prefix;
        public String label;
        public List<String> scopes;
        @SerializedName("created_at")
        public String createdAt;
    }

    public static class TeamKeyListResponse {
        public List<TeamKey> keys;
    }
}
