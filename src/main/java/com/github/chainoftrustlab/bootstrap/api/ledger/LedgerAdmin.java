package com.github.chainoftrustlab.bootstrap.api.ledger;

import com.github.chainoftrustlab.bootstrap.api.http.Response;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import java.time.Duration;
import java.util.Map;

/// The web server of the ledger (VON network), at http://<host[:port]>.
public final class LedgerAdmin {
    private final RestClient rest;

    public LedgerAdmin(String host) {
        this.rest = new RestClient("ledger", host, Map.of(), Duration.ofSeconds(10));
    }

    public String host() {
        return rest.host();
    }

    /// GET /status: may fail while the ledger starts
    public Response status() {
        return rest.tryGet("/status");
    }
}
