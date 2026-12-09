package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.RestClient;

public final class Wallet {
    private final RestClient rest;

    Wallet(RestClient rest) {
        this.rest = rest;
    }

    public String didPublic() {
        return rest.get("/wallet/did/public").path("result").path("did").asText("");
    }
}
