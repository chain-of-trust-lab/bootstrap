package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;

import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// A role credential in both formats, as its holder's wallet keeps them. The JSON-LD credential stays JSON in the record:
/// the accessors read the single values the shape check has already confirmed.
public record RoleCredential(AnonCredsCredential anoncreds, W3cRecord jsonLd) {
    public String credentialId() {
        return anoncreds.referent();
    }

    public String anoncredsRole() {
        return anoncreds.attr("role");
    }

    public String anoncredsScope() {
        return anoncreds.attr("scope");
    }

    public String issuedAt() {
        return anoncreds.attr("issued_at");
    }

    public String recordId() {
        return jsonLd.recordId();
    }

    public String jsonLdRole() {
        return jsonLd.subject().path("role").asText();
    }

    public String actorType() {
        return texts(jsonLd.subject().path("type")).getFirst();
    }

    public String jsonLdScope() {
        return jsonLd.subject().path("scope").asText();
    }

    public String issuanceDate() {
        return jsonLd.credValue().path("issuanceDate").asText();
    }
}
