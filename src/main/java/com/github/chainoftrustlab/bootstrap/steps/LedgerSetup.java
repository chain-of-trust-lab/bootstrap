package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Query;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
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
public enum LedgerSetup {
    INSTANCE;

    /// what the next steps need
    ///
    /// @param issuerDidChanged true if this run wrote a new issuer_did to ledger-ids.json: the project agent's
    ///                         controller still trusts the old one
    public record Result(Did issuerDid, String schemaId, String credDefId, boolean issuerDidChanged) {}

    public Result run(Context context) {
        var issuer = context.issuer();
        var issuerDid = context.agents().publicDid(Agents.ISSUER);
        System.out.printf("Issuer DID: %s%n", issuerDid);

        var verkey = issuer.tryGet("/ledger/did-verkey%s".formatted(Query.of("did", issuerDid.id())));
        if (!verkey.ok() || !hasValue(verkey.json().path("verkey"))) {
            throw Fail.ofDidNotOnLedger(issuer.name(), issuerDid);
        }
        var schemaId = ensureSchema(issuer, issuerDid);
        var credDefId = ensureCredDef(issuer, issuerDid, schemaId);

        var ledgerIds = context.ledgerIds();
        var issuerDidChanged = !ledgerIds.previousIssuerDid().equals(issuerDid.id());
        ledgerIds.write(context.config().ledgerHost(), issuerDid, schemaId, credDefId);
        return new Result(issuerDid, schemaId, credDefId, issuerDidChanged);
    }

    private static String ensureSchema(AgentAdmin issuer, Did issuerDid) {
        var created = issuer.get("/schemas/created%s".formatted(Query.of("schema_issuer_did", issuerDid.id(),
                "schema_name", SCHEMA_NAME, "schema_version", SCHEMA_VERSION)));
        var existing = firstOnLedger(issuer, texts(created.path("schema_ids")), "/schemas/", "schema");
        if (existing.isPresent()) {
            System.out.printf("Schema exists: %s%n", existing.get());
            return existing.get();
        }
        var sent = issuer.post("/schemas", obj(
                "schema_name", SCHEMA_NAME, "schema_version", SCHEMA_VERSION, "attributes", SCHEMA_ATTRIBUTES));
        var schemaId = firstText(sent, "/schema_id", "/sent/schema_id");
        if (schemaId.isEmpty()) throw Fail.ofNoSchemaId(sent);
        System.out.printf("Schema created: %s%n", schemaId);
        return schemaId;
    }

    private static String ensureCredDef(AgentAdmin issuer, Did issuerDid, String schemaId) {
        var created = issuer.get("/credential-definitions/created%s"
                .formatted(Query.of("schema_id", schemaId, "issuer_did", issuerDid.id())));
        // /created cannot filter by tag: the tag is the last segment of the id
        var withTag = texts(created.path("credential_definition_ids")).stream()
                .filter(id -> id.endsWith(":%s".formatted(CRED_DEF_TAG)))
                .toList();
        // an unknown credential definition returns 200 with "credential_definition": null
        var existing = firstOnLedger(issuer, withTag, "/credential-definitions/", "credential_definition");
        if (existing.isPresent()) {
            System.out.printf("Credential definition exists: %s%n", existing.get());
            return existing.get();
        }

        System.out.println("Creating credential definition (can take a minute)...");
        var sent = issuer.call("POST", "/credential-definitions",
                obj("schema_id", schemaId, "tag", CRED_DEF_TAG, "support_revocation", false));
        if (!sent.ok()) {
            if (sent.body().contains("but not on ledger")) {
                throw Fail.ofCredDefFromPreviousLedger(issuer.name());
            }
            if (sent.body().contains("but not in wallet")) {
                throw Fail.ofCredDefKeyNotInWallet(issuer.name());
            }
            throw Fail.ofCredDefFailed(sent.status(), sent.body());
        }
        var id = firstText(sent.json(), "/credential_definition_id", "/sent/credential_definition_id");
        if (id.isEmpty()) throw Fail.ofNoCredDefId(sent.body());
        System.out.printf("Credential definition created: %s%n", id);
        return id;
    }

    /// the first of these ids that the issuer finds on the current ledger: wallet records survive a ledger rebuild
    private static Optional<String> firstOnLedger(AgentAdmin issuer, List<String> ids, String path, String field) {
        return ids.stream()
                .filter(id -> {
                    var response = issuer.tryGet("%s%s".formatted(path, id));
                    return response.ok() && hasValue(response.json().path(field));
                })
                .findFirst();
    }
}
