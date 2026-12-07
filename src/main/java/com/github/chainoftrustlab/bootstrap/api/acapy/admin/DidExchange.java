package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;

/// /didexchange
public final class DidExchange {
    private final RestClient rest;

    DidExchange(RestClient rest) {
        this.rest = rest;
    }

    /// POST /didexchange/create-request: requests a connection to a public DID, with the agent's own public DID on it
    public void createRequest(String theirPublicDid, String alias) {
        var query = Query.of(
                "their_public_did", theirPublicDid,
                "use_public_did", "true",
                "alias", alias
        );
        rest.post("/didexchange/create-request%s".formatted(query), null);
    }
}
