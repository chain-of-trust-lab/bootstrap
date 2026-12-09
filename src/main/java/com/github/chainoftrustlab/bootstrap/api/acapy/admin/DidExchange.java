package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;

public final class DidExchange {
    private final RestClient rest;

    DidExchange(RestClient rest) {
        this.rest = rest;
    }

    public void createRequest(String theirPublicDid, String alias) {
        var query = Query.of(
                "their_public_did", theirPublicDid,
                "use_public_did", "true",
                "alias", alias
        );
        rest.post("/didexchange/create-request%s".formatted(query), null);
    }
}
