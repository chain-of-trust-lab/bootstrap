package com.github.chainoftrustlab.bootstrap.acapy.dto;

import java.util.Map;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

/// An AnonCreds credential in a holder's wallet (GET /credentials).
public record AnonCredsCredential(String referent, Map<String, String> attrs) {
    public AnonCredsCredential {
        referent = orEmpty(referent);
        attrs = attrs == null ? Map.of() : attrs;
    }

    /// the attribute's value, or "" if the credential has none
    public String attr(String name) {
        return orEmpty(attrs.get(name));
    }
}
