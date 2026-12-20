package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public record LedgerIdsFile(JsonFile file) {
    public static LedgerIdsFile in(Path directory) {
        return new LedgerIdsFile(new JsonFile(directory.resolve("ledger-ids.json")));
    }

    public String previousIssuerDid() {
        return file.read()
                .map(ids -> ids.path("issuer_did").asText(""))
                .orElse("");
    }

    public void write(String ledgerHost, Did issuerDid, String schemaId, String credDefId, String repositoryCredDefId) {
        file.write(obj(
                "ledger_host", ledgerHost,
                "issuer_did", issuerDid.id(),
                "schema_id", schemaId,
                "cred_def_id", credDefId,
                "repository_cred_def_id", repositoryCredDefId));
    }
}
