package com.github.chainoftrustlab.bootstrap.api.ledger;

import com.github.chainoftrustlab.acapy.http.Response;
import com.github.chainoftrustlab.acapy.http.RestClient;
import java.time.Duration;
import java.util.Map;

public final class LedgerAdmin {
    private final RestClient rest;

    public LedgerAdmin(String host) {
        this.rest = new RestClient("ledger", "http://%s".formatted(host), Map.of(), Duration.ofSeconds(10));
    }

    public String host() {
        return rest.host();
    }

    public Response status() {
        return rest.tryGet("/status");
    }
}
