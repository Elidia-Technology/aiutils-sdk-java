package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.TeamModels.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Teams {
    private final HttpTransport transport;

    public Teams(HttpTransport transport) {
        this.transport = transport;
    }

    public Team create(String name) {
        Map<String, String> body = new HashMap<>();
        body.put("name", name);
        return transport.request("POST", "/v1/teams", body, Team.class);
    }

    public List<Team> list() {
        TeamListResponse resp = transport.request("GET", "/v1/teams", null, TeamListResponse.class);
        return resp.teams;
    }

    public Team get(String teamId) {
        return transport.request("GET", "/v1/teams/" + teamId, null, Team.class);
    }

    public void addMember(String teamId, String developerId, String role) {
        if (role == null || role.isEmpty()) {
            role = "member";
        }
        Map<String, String> body = new HashMap<>();
        body.put("developer_id", developerId);
        body.put("role", role);
        transport.request("POST", "/v1/teams/" + teamId + "/members", body, Map.class);
    }

    public void removeMember(String teamId, String developerId) {
        transport.request("DELETE", "/v1/teams/" + teamId + "/members/" + developerId, null, null);
    }

    public void assignKey(String keyId, String teamId) {
        Map<String, String> body = new HashMap<>();
        body.put("key_id", keyId);
        body.put("team_id", teamId);
        transport.request("POST", "/v1/teams/assign-key", body, Map.class);
    }

    public List<TeamKey> listKeys(String teamId) {
        TeamKeyListResponse resp = transport.request("GET", "/v1/teams/" + teamId + "/keys",
                null, TeamKeyListResponse.class);
        return resp.keys;
    }
}
