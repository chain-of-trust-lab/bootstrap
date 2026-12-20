package com.github.chainoftrustlab.bootstrap.setup;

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

public enum LedgerSetup {
    INSTANCE;

    public record Result(
            Did issuerDid,
            String schemaId,
            String credDefId,
            String repositoryCredDefId,
            boolean issuerDidChanged
    ) {}

    public Progress.OnLedger run(Progress.Started started) {
        var context = started.context();
        var issuer = started.actors().issuer();
        var repository = started.actors().custodian();
        var issuerDid = issuer.did();
        System.out.printf("Issuer DID: %s%n", issuerDid);
        System.out.printf("Repository DID: %s%n", repository.did());

        requireOnLedger(issuer);
        requireOnLedger(repository);
        var schemaId = ensureSchema(issuer.agent(), issuerDid);
        var credDefId = ensureCredDef(issuer.agent(), issuerDid, schemaId);
        var repositoryCredDefId = ensureCredDef(repository.agent(), repository.did(), schemaId);

        var ledgerIds = context.ledgerIds();
        var issuerDidChanged = !ledgerIds.previousIssuerDid().equals(issuerDid.id());
        ledgerIds.write(context.config().ledgerHost(), issuerDid, schemaId, credDefId, repositoryCredDefId);
        var result = new Result(issuerDid, schemaId, credDefId, repositoryCredDefId, issuerDidChanged);
        return new Progress.OnLedger(context, started.actors(), result);
    }

    private static void requireOnLedger(Actor actor) {
        if (actor.agent().ledger().didVerkey(actor.did().id()).isEmpty()) throw Fail.ofDidNotOnLedger(actor.name(), actor.did());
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
