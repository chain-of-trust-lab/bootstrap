package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

import static com.github.chainoftrustlab.acapy.support.Json.obj;

public record LedgerIdsFile(JsonFile file) {
    /// a target app's repository agent and the credential definition it issues role credentials with
    public record Repository(TargetApp targetApp, Did did, String credDefId) {
        private ObjectNode apply() {
            return obj(
                    "repository", targetApp.repository(),
                    "repository_did", did.id(),
                    "repository_cred_def_id", credDefId
            );
        }
    }

    public static LedgerIdsFile in(Path directory) {
        return new LedgerIdsFile(new JsonFile(directory.resolve("ledger-ids.json")));
    }

    public String previousIssuerDid() {
        return file.read()
                .map(ids -> ids.path("issuer_did").asText(""))
                .orElse("");
    }

    public void write(String ledgerHost, Did issuerDid, String schemaId, String credDefId, List<Repository> repositories) {
        var targetApps = new LinkedHashMap<String, ObjectNode>();
        repositories.forEach(repository -> targetApps.put(repository.targetApp().app(), repository.apply()));

        file.write(obj(
                "ledger_host", ledgerHost,
                "issuer_did", issuerDid.id(),
                "schema_id", schemaId,
                "cred_def_id", credDefId,
                "target_apps", targetApps));
    }
}
