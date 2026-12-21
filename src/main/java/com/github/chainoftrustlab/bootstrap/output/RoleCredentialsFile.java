package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.bootstrap.domain.RoleCredential;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

import static com.github.chainoftrustlab.acapy.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_SCHEMA;

public record RoleCredentialsFile(JsonFile file) {
    public record Holder(String agent, Did did, String connectionId, RoleCredential credential) {}

    /// the role credentials an issuer issued to the agents of one target app
    public record Issued(TargetApp targetApp, Did issuerDid, String credDefId, List<Holder> holders) {
        private ObjectNode apply() {
            return obj(
                    "repository", targetApp.repository(),
                    "issuer_did", issuerDid.id(),
                    "cred_def_id", credDefId,
                    "credentials", holders.stream()
                            .map(RoleCredentialsFile::entry)
                            .toList());
        }
    }

    public static RoleCredentialsFile ofOrganizationIn(Path directory) {
        return new RoleCredentialsFile(new JsonFile(directory.resolve("role-credentials.json")));
    }

    public static RoleCredentialsFile ofRepositoryIn(Path directory) {
        return new RoleCredentialsFile(new JsonFile(directory.resolve("repository-role-credentials.json")));
    }

    public void write(List<Issued> issued) {
        var targetApps = new LinkedHashMap<String, ObjectNode>();
        issued.forEach(i -> targetApps.put(i.targetApp().app(), i.apply()));

        file.write(obj(
                "json_ld_context", ROLE_CONTEXT,
                "json_ld_schema", ROLE_SCHEMA,
                "target_apps", targetApps));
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
