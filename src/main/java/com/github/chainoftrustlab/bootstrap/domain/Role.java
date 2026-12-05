package com.github.chainoftrustlab.bootstrap.domain;

/// A role of the chain of trust: its AnonCreds name and the JSON-LD type of its holder.
public record Role(String anoncreds, String actorType) {
    /// the JSON-LD role is the AnonCreds role without spaces, e.g. DeployGate
    public String term() {
        return anoncreds.replace(" ", "");
    }
}
