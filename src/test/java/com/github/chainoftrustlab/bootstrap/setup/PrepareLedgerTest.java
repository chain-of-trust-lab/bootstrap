package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. PrepareLedgerTest.")
class PrepareLedgerTest {
    private static final String SCHEMA = "DidO:2:RoleCredential:1.0";
    private static final String CRED_DEF = "DidO:3:CL:1:role";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Progress.EnvironmentChecked started;
    private final PrepareLedger target = PrepareLedger.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        started = new Progress.EnvironmentChecked(Agents.context(acapy, outputDir), Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO"));
        acapy.on("organization", "GET", "/ledger/did-verkey", Reply.ok("{\"verkey\": \"V1\"}"));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the organization's DID is not on the ledger, WHEN run, THEN fails with the hint to recreate the agents")
    @Test
    void test1() {
        // given
        acapy.on("organization", "GET", "/ledger/did-verkey", Reply.status(404, "{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(started));

        // then
        then(actual).hasMessage(Fail.ofDidNotOnLedger("organization", new Did("DidO")).getMessage());
    }

    @DisplayName("T2. GIVEN a schema and a credential definition on the ledger, WHEN run, THEN reuses them and writes ledger-ids.json")
    @Test
    void test2() throws IOException {
        // given
        previousRunWith("DidO");
        onLedger(SCHEMA, CRED_DEF);

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger()).isEqualTo(new PrepareLedger.Result(new Did("DidO"), SCHEMA, CRED_DEF));
        then(acapy.calls("organization", "POST", "/schemas")).isEmpty();
        then(acapy.calls("organization", "POST", "/credential-definitions")).isEmpty();
        var ledgerIds = Data.parse(Files.readString(outputDir.resolve("ledger-ids.json")), JsonNode.class);
        then(ledgerIds.path("cred_def_id").asText()).isEqualTo(CRED_DEF);
        then(ledgerIds.path("target_apps").properties()).isEmpty();
    }

    @DisplayName("T3. GIVEN no ledger-ids.json, WHEN run, THEN writes the issuer_did and stops before any repository agent starts")
    @Test
    void test3() throws IOException {
        // given
        onLedger(SCHEMA, CRED_DEF);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(started));

        // then
        then(actual).hasMessage(Fail.ofIssuerDidChanged().getMessage());
        then(issuerDidInFile()).isEqualTo("DidO");
    }

    @DisplayName("T4. GIVEN ledger-ids.json with another issuer_did, WHEN run, THEN stops the same way and records the new one")
    @Test
    void test4() throws IOException {
        // given
        previousRunWith("DidOld");
        onLedger(SCHEMA, CRED_DEF);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(started));

        // then
        then(actual).hasMessage(Fail.ofIssuerDidChanged().getMessage());
        then(issuerDidInFile()).isEqualTo("DidO");
    }

    @DisplayName("T5. GIVEN ids the wallet remembers but the ledger does not have, WHEN run, THEN creates new ones")
    @Test
    void test5() {
        // given
        previousRunWith("DidO");
        acapy.on("organization", "GET", "/schemas/created", Reply.ok("{\"schema_ids\": [\"Old:2:RoleCredential:1.0\"]}"));
        acapy.on("organization", "GET", "/schemas/Old:2:RoleCredential:1.0", Reply.status(404, "{}"));
        acapy.on("organization", "POST", "/schemas", Reply.ok("{\"schema_id\": \"%s\"}".formatted(SCHEMA)));
        acapy.on("organization", "GET", "/credential-definitions/created", Reply.ok("{\"credential_definition_ids\": [\"Old:3:CL:1:role\"]}"));
        acapy.on("organization", "GET", "/credential-definitions/Old:3:CL:1:role", Reply.ok("{\"credential_definition\": null}"));
        acapy.on("organization", "POST", "/credential-definitions", Reply.ok("{\"credential_definition_id\": \"%s\"}".formatted(CRED_DEF)));

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger().schemaId()).isEqualTo(SCHEMA);
        then(actual.ledger().credDefId()).isEqualTo(CRED_DEF);
        acapy.call("organization", "POST", "/schemas");
        acapy.call("organization", "POST", "/credential-definitions");
    }

    @DisplayName("T6. GIVEN only a credential definition with another tag, WHEN run, THEN creates one with the role tag")
    @Test
    void test6() {
        // given
        previousRunWith("DidO");
        onLedger(SCHEMA, "DidO:3:CL:1:other");
        acapy.on("organization", "POST", "/credential-definitions", Reply.ok("{\"credential_definition_id\": \"%s\"}".formatted(CRED_DEF)));

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger().credDefId()).isEqualTo(CRED_DEF);
        then(acapy.calls("organization", "GET", "/credential-definitions/DidO:3:CL:1:other")).isEmpty();
    }

    private void previousRunWith(String issuerDid) {
        started.context().ledgerIds().write("ledger.example", new Did(issuerDid), SCHEMA, CRED_DEF, List.of());
    }

    private String issuerDidInFile() throws IOException {
        return Data.parse(Files.readString(outputDir.resolve("ledger-ids.json")), JsonNode.class).path("issuer_did").asText();
    }

    private void credDefOnLedger(String agent, String credDefId) {
        var credDefIds = "{\"credential_definition_ids\": [\"%s\"]}".formatted(credDefId);
        var credDef = "{\"credential_definition\": {\"id\": \"%s\"}}".formatted(credDefId);

        acapy.on(agent, "GET", "/credential-definitions/created", Reply.ok(credDefIds));
        acapy.on(agent, "GET", "/credential-definitions/%s".formatted(credDefId), Reply.ok(credDef));
    }

    private void onLedger(String schemaId, String credDefId) {
        var schemaIds = "{\"schema_ids\": [\"%s\"]}".formatted(schemaId);
        var schema = "{\"schema\": {\"id\": \"%s\"}}".formatted(schemaId);

        acapy.on("organization", "GET", "/schemas/created", Reply.ok(schemaIds));
        acapy.on("organization", "GET", "/schemas/%s".formatted(schemaId), Reply.ok(schema));
        credDefOnLedger("organization", credDefId);
    }
}
