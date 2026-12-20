package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowable;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. LedgerSetupTest.")
class LedgerSetupTest {
    private static final String SCHEMA = "DidO:2:RoleCredential:1.0";
    private static final String CRED_DEF = "DidO:3:CL:1:role";
    private static final String REPOSITORY_CRED_DEF = "DidR:3:CL:1:role";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Progress.Started started;
    private final LedgerSetup target = LedgerSetup.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        var actors = Agents.actors(
                Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO"),
                Agents.actor(acapy, Role.RELEASE_CUSTODIAN, "DidR")
        );
        started = new Progress.Started(Agents.context(acapy, outputDir, "organization", "repository"), actors);
        acapy.on("organization", "GET", "/ledger/did-verkey", Reply.ok("{\"verkey\": \"V1\"}"));
        acapy.on("repository", "GET", "/ledger/did-verkey", Reply.ok("{\"verkey\": \"V2\"}"));
        credDefOnLedger("repository", REPOSITORY_CRED_DEF);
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
        onLedger(SCHEMA, CRED_DEF);

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger()).isEqualTo(new LedgerSetup.Result(new Did("DidO"), SCHEMA, CRED_DEF, REPOSITORY_CRED_DEF, true));
        then(acapy.calls("organization", "POST", "/schemas")).isEmpty();
        then(acapy.calls("organization", "POST", "/credential-definitions")).isEmpty();
        then(acapy.calls("repository", "POST", "/credential-definitions")).isEmpty();
        then(acapy.call("repository", "GET", "/credential-definitions/created").query())
                .containsEntry("schema_id", SCHEMA)
                .containsEntry("issuer_did", "DidR");
        var ledgerIds = Files.readString(outputDir.resolve("ledger-ids.json"));
        then(ledgerIds).contains(
                "\"cred_def_id\": \"%s\"".formatted(CRED_DEF),
                "\"repository_cred_def_id\": \"%s\"".formatted(REPOSITORY_CRED_DEF)
        );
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

    @DisplayName("T6. GIVEN the repository's DID is not on the ledger, WHEN run, THEN fails: the repository writes its own credential definition")
    @Test
    void test6() {
        // given
        onLedger(SCHEMA, CRED_DEF);
        acapy.on("repository", "GET", "/ledger/did-verkey", Reply.status(404, "{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(started));

        // then
        then(actual).hasMessage(Fail.ofDidNotOnLedger("repository", new Did("DidR")).getMessage());
    }

    @DisplayName("T7. GIVEN the repository has no credential definition, WHEN run, THEN it creates one on the organization's schema")
    @Test
    void test7() {
        // given
        onLedger(SCHEMA, CRED_DEF);
        acapy.on("repository", "GET", "/credential-definitions/created", Reply.ok("{\"credential_definition_ids\": []}"));
        acapy.on("repository", "POST", "/credential-definitions",
                Reply.ok("{\"credential_definition_id\": \"%s\"}".formatted(REPOSITORY_CRED_DEF)));

        // when
        var actual = target.run(started);

        // then
        then(actual.ledger().repositoryCredDefId()).isEqualTo(REPOSITORY_CRED_DEF);
        then(acapy.call("repository", "POST", "/credential-definitions").body()).contains("\"schema_id\":\"%s\"".formatted(SCHEMA));
        then(acapy.calls("organization", "POST", "/credential-definitions")).isEmpty();
    }

    @DisplayName("T8. WHEN creating the credential definition fails")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test8(String name, String answer, RuntimeException expected) {
        // given
        onLedger(SCHEMA, CRED_DEF);
        acapy.on("repository", "GET", "/credential-definitions/created", Reply.ok("{\"credential_definition_ids\": []}"));
        acapy.on("repository", "POST", "/credential-definitions", Reply.status(400, answer));

        // when
        var actual = catchThrowable(() -> target.run(started));

        // then
        then(actual).isExactlyInstanceOf(expected.getClass()).hasMessage(expected.getMessage());
    }

    private static Stream<Arguments> test8() {
        return Stream.of(
                Arguments.of("from a previous ledger, with the rebuild", "{\"detail\": \"in wallet but not on ledger\"}",
                        Fail.ofCredDefFromPreviousLedger("repository")),
                Arguments.of("key not in the wallet, with the rebuild", "{\"detail\": \"on ledger but not in wallet\"}",
                        Fail.ofCredDefKeyNotInWallet("repository")),
                Arguments.of("any other failure, as the library says", "{\"detail\": \"boom\"}",
                        AcaPyFail.ofCredDefFailed(400, "{\"detail\": \"boom\"}"))
        );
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
