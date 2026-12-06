package com.github.chainoftrustlab.bootstrap.domain;

import java.util.List;

/// What a role credential is: its ledger schema for AnonCreds, and its context, JSON Schema and proof for JSON-LD.
/// The JSON-LD parts are published at [...](https://chain-of-trust-lab.github.io/contexts/role/v1).
public final class Vocabulary {
    // AnonCreds, on the ledger
    public static final String SCHEMA_NAME = "RoleCredential";
    public static final String SCHEMA_VERSION = "1.0";
    public static final List<String> SCHEMA_ATTRIBUTES = List.of("role", "holder_did", "scope", "issued_at");
    public static final String CRED_DEF_TAG = "role";
    public static final String SCOPE = "project:github.com/chain-of-trust-lab/rest-api";

    // W3C JSON-LD
    public static final String VC_CONTEXT = "https://www.w3.org/2018/credentials/v1";
    public static final String ROLE_CONTEXT = "https://chain-of-trust-lab.github.io/contexts/role/v1.jsonld";
    public static final String ROLE_SCHEMA = "https://chain-of-trust-lab.github.io/contexts/role/v1.schema.json";
    public static final String REPOSITORY = "https://github.com/chain-of-trust-lab/rest-api";
    /// the only proof type ACA-Py signs with a did:sov key
    public static final String PROOF_TYPE = "Ed25519Signature2018";
    /// what the project agent's controller asks for in its role request (input descriptor schema)
    public static final String ROLE_TYPE = "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential";

    private Vocabulary() {}
}
