package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.RoleCredential;
import java.nio.file.Path;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_SCHEMA;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public record RoleCredentialsFile(JsonFile file) {
    public record Holder(String agent, Did did, String connectionId, RoleCredential credential) {}

    public static RoleCredentialsFile ofOrganizationIn(Path directory) {
        return new RoleCredentialsFile(new JsonFile(directory.resolve("role-credentials.json")));
    }

    public static RoleCredentialsFile ofRepositoryIn(Path directory) {
        return new RoleCredentialsFile(new JsonFile(directory.resolve("repository-role-credentials.json")));
    }

    public void write(Did issuerDid, String credDefId, List<Holder> holders) {
        file.write(obj(
                "issuer_did", issuerDid.id(),
                "cred_def_id", credDefId,
                "json_ld_context", ROLE_CONTEXT,
                "json_ld_schema", ROLE_SCHEMA,
                "credentials", holders.stream()
                        .map(RoleCredentialsFile::entry)
                        .toList()));
    }

    private static ObjectNode entry(Holder holder) {
        var credential = holder.credential();
        return obj(
                "agent", holder.agent(),
                "did", holder.did().id(),
                "connection_id", holder.connectionId(),
                "anoncreds", obj(
                        "credential_id", credential.credentialId(),
                        "role", credential.anoncredsRole(),
                        "scope", credential.anoncredsScope(),
                        "issued_at", credential.issuedAt()),
                "json_ld", obj(
                        "record_id", credential.recordId(),
                        "role", credential.jsonLdRole(),
                        "type", credential.actorType(),
                        "scope", credential.jsonLdScope(),
                        "issuance_date", credential.issuanceDate()));
    }
}
