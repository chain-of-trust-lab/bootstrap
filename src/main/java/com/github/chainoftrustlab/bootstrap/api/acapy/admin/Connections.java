package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

public final class Connections {
    private final RestClient rest;

    Connections(RestClient rest) {
        this.rest = rest;
    }

    public List<Connection> get() {
        return get(null);
    }

    public List<Connection> get(String theirPublicDid) {
        var query = Query.of("their_public_did", theirPublicDid);
        var response = rest.get("/connections%s".formatted(query));
        return Json.list(response.path("results"), Connection.class);
    }

    public void delete(String connectionId) {
        rest.delete("/connections/%s".formatted(connectionId));
    }
}
