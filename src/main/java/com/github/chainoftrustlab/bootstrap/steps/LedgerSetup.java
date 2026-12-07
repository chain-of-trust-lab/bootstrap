package com.github.chainoftrustlab.bootstrap.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.CRED_DEF_TAG;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_ATTRIBUTES;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_NAME;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCHEMA_VERSION;

/// Registers the RoleCredential schema and credential definition through the issuer, or reuses them, and writes
/// ledger-ids.json.
public enum LedgerSetup {
    INSTANCE;

    /// what the next steps need
    ///
    /// @param issuerDidChanged ledger-ids.json had another issuer_did, which project-controller still trusts
    public record Result(Did issuerDid, String schemaId, String credDefId, boolean issuerDidChanged) {}

    public Stage.OnLedger run(Stage.Started started) {
        var context = started.context();
        var issuer = context.issuer();
        var issuerDid = context.publicDid(Context.ISSUER);
        System.out.printf("Issuer DID: %s%n", issuerDid);

        if (issuer.ledger().didVerkey(issuerDid.id()).isEmpty()) throw Fail.ofDidNotOnLedger(issuer.name(), issuerDid);
        var schemaId = ensureSchema(issuer, issuerDid);
        var credDefId = ensureCredDef(issuer, issuerDid, schemaId);

        var ledgerIds = context.ledgerIds();
        var issuerDidChanged = !ledgerIds.previousIssuerDid().equals(issuerDid.id());
        ledgerIds.write(context.config().ledgerHost(), issuerDid, schemaId, credDefId);
        return new Stage.OnLedger(context, new Result(issuerDid, schemaId, credDefId, issuerDidChanged));
    }

    private static String ensureSchema(AgentAdmin issuer, Did issuerDid) {
        var schemas = issuer.schemas();
        var existing = firstOnLedger(schemas.created(issuerDid.id(), SCHEMA_NAME, SCHEMA_VERSION), schemas::get);

        if (existing.isPresent()) {
            System.out.printf("Schema exists: %s%n", existing.get());
            return existing.get();
        }

        var schemaId = schemas.post(SCHEMA_NAME, SCHEMA_VERSION, SCHEMA_ATTRIBUTES);
        System.out.printf("Schema created: %s%n", schemaId);
        return schemaId;
    }

    private static String ensureCredDef(AgentAdmin issuer, Did issuerDid, String schemaId) {
        var credentialDefinitions = issuer.credentialDefinitions();
        // /created cannot filter by tag: the tag is the last segment of the id
        var withTag = credentialDefinitions.created(schemaId, issuerDid.id()).stream()
                .filter(id -> id.endsWith(":%s".formatted(CRED_DEF_TAG)))
                .toList();
        var existing = firstOnLedger(withTag, credentialDefinitions::get);
        if (existing.isPresent()) {
            System.out.printf("Credential definition exists: %s%n", existing.get());
            return existing.get();
        }

        System.out.println("Creating credential definition (can take a minute)...");
        var id = credentialDefinitions.post(schemaId, CRED_DEF_TAG, false);
        System.out.printf("Credential definition created: %s%n", id);
        return id;
    }

    /// the first id on the current ledger: wallet records survive a ledger rebuild
    private static Optional<String> firstOnLedger(List<String> ids, Function<String, Optional<JsonNode>> get) {
        return ids.stream()
                .filter(id -> get.apply(id).isPresent())
                .findFirst();
    }
}
