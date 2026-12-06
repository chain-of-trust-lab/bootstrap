package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

/// A W3C credential record in a holder's wallet (POST /credentials/w3c). The credential itself stays JSON: JSON-LD
/// allows one item or a list in many places, and the checks read it as it is.
public record W3cRecord(
        String recordId,
        JsonNode credValue
) {
    public W3cRecord {
        recordId = orEmpty(recordId);
        credValue = credValue == null ? MissingNode.getInstance() : credValue;
    }

    /// the issuer's id: the issuer is a DID or an object with an id
    public String issuerId() {
        var issuer = credValue.path("issuer");
        return (issuer.isObject() ? issuer.path("id") : issuer).asText();
    }

    public JsonNode subject() {
        return credValue.path("credentialSubject");
    }
}
