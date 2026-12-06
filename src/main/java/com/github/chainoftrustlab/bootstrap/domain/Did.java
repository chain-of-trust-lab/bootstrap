package com.github.chainoftrustlab.bootstrap.domain;

/// A public DID by its bare id, as the wallet API returns it.
///
/// Agents use did:sov on purpose: ACA-Py 1.6.2 does not support namespaced did:indy. Credentials and connections hold
/// the full did:sov:<id>, which {@link #sov()} gives.
public record Did(String id) {
    public String sov() {
        return "did:sov:%s".formatted(id);
    }

    /// true if the text is this DID, bare or as did:sov
    public boolean matches(String did) {
        return did.equals(id) || did.equals(sov());
    }

    @Override
    public String toString() {
        return id;
    }
}
