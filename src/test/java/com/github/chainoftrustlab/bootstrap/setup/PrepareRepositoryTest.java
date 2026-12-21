package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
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

import static com.github.chainoftrustlab.bootstrap.testing.Agents.VERIFIED;
import static org.assertj.core.api.BDDAssertions.catchThrowable;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. PrepareRepositoryTest.")
class PrepareRepositoryTest {
    private static final String SCHEMA = "DidO:2:RoleCredential:1.0";
    private static final String CRED_DEF = "DidR:3:CL:1:role";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Progress.LedgerPrepared shared;
    private final PrepareRepository target = PrepareRepository.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        for (var role : TargetAppActors.ROLES) {
            var did = "{\"result\": {\"did\": \"Did%s\"}}".formatted(role == Role.RELEASE_CUSTODIAN ? "R" : role.agent());
            acapy.on(role.agent(), "GET", "/wallet/did/public", Reply.ok(did));
        }
        shared = new Progress.LedgerPrepared(
                Agents.context(acapy, outputDir),
                Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO"),
                new PrepareLedger.Result(new Did("DidO"), SCHEMA, "DidO:3:CL:1:role", false)
        );
        acapy.on("repository", "GET", "/ledger/did-verkey", Reply.ok("{\"verkey\": \"V2\"}"));
        acapy.on("repository", "GET", "/credential-definitions/created", Reply.ok("{\"credential_definition_ids\": []}"));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the repository has no credential definition, WHEN run, THEN it creates one on the organization's schema")
    @Test
    void test1() {
        // given
        acapy.on("repository", "POST", "/credential-definitions", Reply.ok("{\"credential_definition_id\": \"%s\"}".formatted(CRED_DEF)));

        // when
        var actual = target.run(shared, VERIFIED);

        // then
        then(actual.repositoryCredDefId()).isEqualTo(CRED_DEF);
        then(actual.actors().custodian().name()).isEqualTo("repository.verified");
        then(acapy.call("repository", "POST", "/credential-definitions").body()).contains("\"schema_id\":\"%s\"".formatted(SCHEMA));
        then(acapy.calls("organization", "POST", "/credential-definitions")).isEmpty();
    }

    @DisplayName("T2. GIVEN the repository's DID is not on the ledger, WHEN run, THEN fails: the repository writes its own credential definition")
    @Test
    void test2() {
        // given
        acapy.on("repository", "GET", "/ledger/did-verkey", Reply.status(404, "{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(shared, VERIFIED));

        // then
        then(actual).hasMessage(Fail.ofDidNotOnLedger("repository.verified", new Did("DidR")).getMessage());
    }

    @DisplayName("T3. WHEN creating the credential definition fails")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test3(String name, String answer, RuntimeException expected) {
        // given
        acapy.on("repository", "POST", "/credential-definitions", Reply.status(400, answer));

        // when
        var actual = catchThrowable(() -> target.run(shared, VERIFIED));

        // then
        then(actual).isExactlyInstanceOf(expected.getClass()).hasMessage(expected.getMessage());
    }

    private static Stream<Arguments> test3() {
        return Stream.of(
                Arguments.of("from a previous ledger, with the rebuild", "{\"detail\": \"in wallet but not on ledger\"}",
                        Fail.ofCredDefFromPreviousLedger("repository.verified")),
                Arguments.of("key not in the wallet, with the rebuild", "{\"detail\": \"on ledger but not in wallet\"}",
                        Fail.ofCredDefKeyNotInWallet("repository.verified")),
                Arguments.of("any other failure, as the library says", "{\"detail\": \"boom\"}",
                        AcaPyFail.ofCredDefFailed(400, "{\"detail\": \"boom\"}"))
        );
    }
}
