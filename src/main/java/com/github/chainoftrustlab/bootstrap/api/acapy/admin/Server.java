package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.api.http.Response;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;

/// /status
public final class Server {
    private final RestClient rest;

    Server(RestClient rest) {
        this.rest = rest;
    }

    /// GET /status: may fail while the agent starts
    public Response status() {
        return rest.tryGet("/status");
    }

    /// GET /status/config: the agent's settings
    public JsonNode statusConfig() {
        return rest.get("/status/config").path("config");
    }
}
