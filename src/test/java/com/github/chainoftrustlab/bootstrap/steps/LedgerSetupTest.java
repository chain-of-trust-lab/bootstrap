package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. LedgerSetupTest.")
class LedgerSetupTest {
    private static final String SCHEMA = "DidO:2:RoleCredential:1.0";
    private static final String CRED_DEF = "DidO:3:CL:1:role";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Stage.Started started;
    private final LedgerSetup target = LedgerSetup.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        started = new Stage.Started(acapy.context(outputDir, "organization"));
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));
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
        acapy.on("organization", "GET", "/ledger/did-verkey", new Reply(404, "{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(started));

        // then
        then(actual).hasMessage(Fail.ofDidNotOnLedger("organization", new Did("DidO")).getMessage());
    }

    @DisplayName("T2. GIVEN a schema and a credential definition on the ledger, WHEN run, THEN reuses them and writes ledger-ids.json")
    @Test
    void test2() throws IOException {
        // given
        onLedger(SCHEMA, CRED_DEF);

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger()).isEqualTo(new LedgerSetup.Result(new Did("DidO"), SCHEMA, CRED_DEF, true));
        then(acapy.calls("organization", "POST", "/schemas")).isEmpty();
        then(acapy.calls("organization", "POST", "/credential-definitions")).isEmpty();
        then(Files.readString(outputDir.resolve("ledger-ids.json"))).contains("\"cred_def_id\": \"%s\"".formatted(CRED_DEF));
    }

    @DisplayName("T3. GIVEN ledger-ids.json with the same issuer_did, WHEN run, THEN the issuer DID did not change")
    @Test
    void test3() {
        // given
        onLedger(SCHEMA, CRED_DEF);
        target.run(started);

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger().issuerDidChanged()).isFalse();
    }

    @DisplayName("T4. GIVEN ids the wallet remembers but the ledger does not have, WHEN run, THEN creates new ones")
    @Test
    void test4() {
        // given
        acapy.on("organization", "GET", "/schemas/created", Reply.ok("{\"schema_ids\": [\"Old:2:RoleCredential:1.0\"]}"));
        acapy.on("organization", "GET", "/schemas/Old:2:RoleCredential:1.0", new Reply(404, "{}"));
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

    @DisplayName("T5. GIVEN only a credential definition with another tag, WHEN run, THEN creates one with the role tag")
    @Test
    void test5() {
        // given
        onLedger(SCHEMA, "DidO:3:CL:1:other");
        acapy.on("organization", "POST", "/credential-definitions", Reply.ok("{\"credential_definition_id\": \"%s\"}".formatted(CRED_DEF)));

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger().credDefId()).isEqualTo(CRED_DEF);
        then(acapy.calls("organization", "GET", "/credential-definitions/DidO:3:CL:1:other")).isEmpty();
    }

    /// the wallet created this schema and credential definition, and both are on the ledger
    private void onLedger(String schemaId, String credDefId) {
        var schemaIds = "{\"schema_ids\": [\"%s\"]}".formatted(schemaId);
        var schema = "{\"schema\": {\"id\": \"%s\"}}".formatted(schemaId);
        var credDefIds = "{\"credential_definition_ids\": [\"%s\"]}".formatted(credDefId);
        var credDef = "{\"credential_definition\": {\"id\": \"%s\"}}".formatted(credDefId);

        acapy.on("organization", "GET", "/schemas/created", Reply.ok(schemaIds));
        acapy.on("organization", "GET", "/schemas/%s".formatted(schemaId), Reply.ok(schema));
        acapy.on("organization", "GET", "/credential-definitions/created", Reply.ok(credDefIds));
        acapy.on("organization", "GET", "/credential-definitions/%s".formatted(credDefId), Reply.ok(credDef));
    }
}
