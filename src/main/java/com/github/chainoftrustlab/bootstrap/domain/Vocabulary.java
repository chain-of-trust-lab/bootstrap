package com.github.chainoftrustlab.bootstrap.domain;

import java.util.List;

public final class Vocabulary {
    public static final String SCHEMA_NAME = "RoleCredential";
    public static final String SCHEMA_VERSION = "1.0";
    public static final List<String> SCHEMA_ATTRIBUTES = List.of("role", "holder_did", "scope", "issued_at");
    public static final String CRED_DEF_TAG = "role";

    public static final String VC_CONTEXT = "https://www.w3.org/2018/credentials/v1";
    public static final String ROLE_CONTEXT = "https://chain-of-trust-lab.github.io/contexts/role/v1.jsonld";
    public static final String ROLE_SCHEMA = "https://chain-of-trust-lab.github.io/contexts/role/v1.schema.json";
    public static final String REPOSITORY = "https://github.com/chain-of-trust-lab/rest-api";
    /// the AnonCreds scope of the organization's role credential to an actor, which names no repository: AnonCreds
    /// needs a value for every attribute of the schema
    public static final String NO_SCOPE = "";
    /// the only proof type ACA-Py signs with a did:sov key
    public static final String PROOF_TYPE = "Ed25519Signature2018";
    public static final String ROLE_TYPE = "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential";

    private Vocabulary() {}
}
