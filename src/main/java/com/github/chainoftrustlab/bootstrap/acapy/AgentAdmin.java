package com.github.chainoftrustlab.bootstrap.acapy;

import com.github.chainoftrustlab.bootstrap.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;
import java.util.Map;

/// The ACA-Py admin API of one agent, at http://<name>.<domain>.
public final class AgentAdmin extends RestClient {
    private static final String API_KEY = "X-API-Key";

    public AgentAdmin(String name, String domain, String apiKey) {
        super(name, "%s.%s".formatted(name, domain), Map.of(API_KEY, apiKey));
    }

    /// the "results" of a GET, read as this type
    public <T> List<T> results(String path, Class<T> type) {
        return Json.list(get(path).path("results"), type);
    }

    /// the agent's public DID, or "" if it has none
    public String publicDid() {
        return get("/wallet/did/public").path("result").path("did").asText("");
    }

    /// true once the admin API answers. A rejected API key will not get better by waiting, so it fails
    public boolean ready() {
        var status = tryGet("/status").status();
        if (status == 401) {
            throw Fail.ofApiKeyRejected(name());
        }
        return status == 200;
    }
}
