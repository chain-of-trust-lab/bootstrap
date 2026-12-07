package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

/// /connections
public final class Connections {
    private final RestClient rest;

    Connections(RestClient rest) {
        this.rest = rest;
    }

    /// GET /connections: every connection of the agent
    public List<Connection> get() {
        return get(null);
    }

    /// GET /connections?their_public_did=...: the connections to this public DID
    public List<Connection> get(String theirPublicDid) {
        var query = Query.of("their_public_did", theirPublicDid);
        var response = rest.get("/connections%s".formatted(query));
        return Json.list(response.path("results"), Connection.class);
    }

    /// DELETE /connections/{id}
    public void delete(String connectionId) {
        rest.delete("/connections/%s".formatted(connectionId));
    }
}
