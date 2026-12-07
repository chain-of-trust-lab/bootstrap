package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.hasValue;

/// /ledger: the ledger as the agent sees it
public final class Ledger {
    private final RestClient rest;

    Ledger(RestClient rest) {
        this.rest = rest;
    }

    /// GET /ledger/did-verkey: the DID's verkey, if the agent finds the DID on its ledger
    public Optional<String> didVerkey(String did) {
        var query = Query.of("did", did);
        var response = rest.tryGet("/ledger/did-verkey%s".formatted(query));

        if (!response.ok()) return Optional.empty();

        var verkey = response.json().path("verkey");
        return hasValue(verkey) ? Optional.of(verkey.asText()) : Optional.empty();
    }
}
