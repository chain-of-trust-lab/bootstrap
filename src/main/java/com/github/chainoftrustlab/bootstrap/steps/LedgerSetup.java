package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Query;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Outputs;
import java.util.List;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.CRED_DEF_TAG;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_ATTRIBUTES;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_NAME;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_VERSION;
import static com.github.chainoftrustlab.bootstrap.support.Json.firstText;
import static com.github.chainoftrustlab.bootstrap.support.Json.hasValue;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// Step 1: registers the RoleCredential schema and its credential definition on the ledger, through the issuer, and
/// writes ledger-ids.json.
///
/// Agents use wallet-type askar, so this uses the legacy admin endpoints (/schemas, /credential-definitions). The
/// /anoncreds/* endpoints return 403 unless wallet-type is askar-anoncreds.
public final class LedgerSetup {
    static final String RECREATE_HINT = """
            Agents keep the genesis and wallet of the ledger they started with: after a ledger rebuild,
            recreate the agents (./destroy.sh 03.agents && ./create.sh 03.agents) and run the bootstrap again.""";

    /// what the next steps need
    /// @param issuerDidChanged true if this run wrote a new issuer_did to ledger-ids.json: the project agent's
    ///                         controller still trusts the old one
    public record Result(String schemaId, String credDefId, boolean issuerDidChanged) {
    }

    private final String ledgerHost;
    private final AgentAdmin issuer;
    private final Did issuerDid;
    private final Outputs outputs;

    public LedgerSetup(String ledgerHost, AgentAdmin issuer, Did issuerDid, Outputs outputs) {
        this.ledgerHost = ledgerHost;
        this.issuer = issuer;
        this.issuerDid = issuerDid;
        this.outputs = outputs;
    }

    public Result run() {
        var verkey = issuer.tryGet("/ledger/did-verkey" + Query.of("did", issuerDid.id()));
        if (!verkey.ok() || !hasValue(verkey.json().path("verkey"))) {
            throw new Fail(issuer.name() + " DID " + issuerDid + " not found on the ledger through the agent.\n"
                    + RECREATE_HINT);
        }
        var schemaId = ensureSchema();
        var credDefId = ensureCredDef(schemaId);

        // network's 03.agents gives the project agent's controller the issuer_did of this file as its trust anchor
        var previousIssuerDid = outputs.read(Outputs.LEDGER_IDS).map(ids -> ids.path("issuer_did").asText(""));
        var issuerDidChanged = !previousIssuerDid.orElse("").equals(issuerDid.id());
        outputs.write(Outputs.LEDGER_IDS, obj("ledger_host", ledgerHost, "issuer_did", issuerDid.id(),
                "schema_id", schemaId, "cred_def_id", credDefId));
        return new Result(schemaId, credDefId, issuerDidChanged);
    }

    private String ensureSchema() {
        var created = issuer.get("/schemas/created" + Query.of("schema_issuer_did", issuerDid.id(),
                "schema_name", SCHEMA_NAME, "schema_version", SCHEMA_VERSION));
        var existing = firstOnLedger(texts(created.path("schema_ids")), "/schemas/", "schema");
        if (existing.isPresent()) {
            System.out.println("Schema exists: " + existing.get());
            return existing.get();
        }
        var sent = issuer.post("/schemas", obj(
                "schema_name", SCHEMA_NAME, "schema_version", SCHEMA_VERSION, "attributes", SCHEMA_ATTRIBUTES));
        var schemaId = firstText(sent, "/schema_id", "/sent/schema_id");
        if (schemaId.isEmpty()) throw new Fail("POST /schemas returned no schema_id: " + sent);
        System.out.println("Schema created: " + schemaId);
        return schemaId;
    }

    private String ensureCredDef(String schemaId) {
        var created = issuer.get("/credential-definitions/created"
                + Query.of("schema_id", schemaId, "issuer_did", issuerDid.id()));
        // /created cannot filter by tag: the tag is the last segment of the id
        var withTag = texts(created.path("credential_definition_ids")).stream()
                .filter(id -> id.endsWith(":" + CRED_DEF_TAG)).toList();
        // an unknown credential definition returns 200 with "credential_definition": null
        var existing = firstOnLedger(withTag, "/credential-definitions/", "credential_definition");
        if (existing.isPresent()) {
            System.out.println("Credential definition exists: " + existing.get());
            return existing.get();
        }

        System.out.println("Creating credential definition (can take a minute)...");
        var sent = issuer.call("POST", "/credential-definitions",
                obj("schema_id", schemaId, "tag", CRED_DEF_TAG, "support_revocation", false));
        if (!sent.ok()) {
            if (sent.body().contains("but not on ledger")) {
                throw new Fail("the " + issuer.name() + " wallet has a credential definition from a previous ledger.\n"
                        + RECREATE_HINT);
            }
            if (sent.body().contains("but not in wallet")) {
                throw new Fail("the credential definition is on the ledger, but its private key is not in the "
                        + issuer.name() + " wallet\n(the agent was recreated while the ledger was kept). Rebuild the"
                        + " ledger and the agents together:\n./destroy.sh 03.agents 02.ledger && ./create.sh 02.ledger"
                        + " 03.agents 04.bootstrap");
            }
            throw new Fail("POST /credential-definitions failed (" + sent.status() + "): " + sent.body());
        }
        var id = firstText(sent.json(), "/credential_definition_id", "/sent/credential_definition_id");
        if (id.isEmpty()) throw new Fail("POST /credential-definitions returned no id: " + sent.body());
        System.out.println("Credential definition created: " + id);
        return id;
    }

    /// the first of these ids that the issuer finds on the current ledger: wallet records survive a ledger rebuild
    private Optional<String> firstOnLedger(List<String> ids, String path, String field) {
        return ids.stream().filter(id -> {
            var response = issuer.tryGet(path + id);
            return response.ok() && hasValue(response.json().path(field));
        }).findFirst();
    }
}
