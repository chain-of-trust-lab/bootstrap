package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_SCHEMA;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// role-credentials.json: the role credentials every holder has, in both formats.
public record RoleCredentialsFile(JsonFile file) {
    /// one holder: its connection from the issuer and its AnonCreds and JSON-LD role credentials
    public record Holder(String agent, Did did, String connectionId, AnonCredsCredential anoncreds,
            W3cRecord jsonLd) {}

    public static RoleCredentialsFile in(Path directory) {
        return new RoleCredentialsFile(new JsonFile(directory.resolve("role-credentials.json")));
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
        var anoncreds = holder.anoncreds();
        var vc = holder.jsonLd().credValue();
        var credentialSubject = holder.jsonLd().subject();
        return obj(
                "agent", holder.agent(),
                "did", holder.did().id(),
                "connection_id", holder.connectionId(),
                "anoncreds", obj(
                        "credential_id", anoncreds.referent(),
                        "role", anoncreds.attr("role"),
                        "scope", anoncreds.attr("scope"),
                        "issued_at", anoncreds.attr("issued_at")),
                "json_ld", obj(
                        "record_id", holder.jsonLd().recordId(),
                        "role", credentialSubject.path("role").asText(),
                        "type", texts(credentialSubject.path("type")).getFirst(),
                        "scope", credentialSubject.path("scope").asText(),
                        "issuance_date", vc.path("issuanceDate").asText()));
    }
}
