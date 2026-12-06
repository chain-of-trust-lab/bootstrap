package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// ledger-ids.json: the issuer DID and the ids of the RoleCredential schema and credential definition on the ledger.
///
/// It is tracked in git: network's 03.agents gives the project agent's controller its issuer_did as the trust anchor.
public record LedgerIdsFile(JsonFile file) {
    public static LedgerIdsFile in(Path directory) {
        return new LedgerIdsFile(new JsonFile(directory.resolve("ledger-ids.json")));
    }

    /// the issuer_did the previous run wrote, or "" if there was none
    public String previousIssuerDid() {
        return file.read()
                .map(ids -> ids.path("issuer_did").asText(""))
                .orElse("");
    }

    public void write(String ledgerHost, Did issuerDid, String schemaId, String credDefId) {
        file.write(obj(
                "ledger_host", ledgerHost,
                "issuer_did", issuerDid.id(),
                "schema_id", schemaId,
                "cred_def_id", credDefId));
    }
}
