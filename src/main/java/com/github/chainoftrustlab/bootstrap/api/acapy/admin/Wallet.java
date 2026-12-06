package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.RestClient;

/// /wallet
public final class Wallet {
    private final RestClient rest;

    Wallet(RestClient rest) {
        this.rest = rest;
    }

    /// GET /wallet/did/public: the agent's public DID, or "" if it has none
    public String didPublic() {
        return rest.get("/wallet/did/public").path("result").path("did").asText("");
    }
}
