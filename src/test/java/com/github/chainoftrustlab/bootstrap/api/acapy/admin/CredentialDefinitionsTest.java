package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. CredentialDefinitionsTest.")
class CredentialDefinitionsTest {
    private static final String WALLET_MISMATCH = "{\"detail\": \"Credential definition D1 is in wallet but not on ledger\"}";
    private static final String KEY_MISSING = "{\"detail\": \"Credential definition D1 is on ledger but not in wallet\"}";

    private StubAcaPy acapy;
    private CredentialDefinitions target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").credentialDefinitions();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN post, THEN sends the credential definition and returns its id")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, String reply, String expected) {
        // given
        acapy.on("organization", "POST", "/credential-definitions", Reply.ok(reply));

        // when
        var actual = target.post("S1", "role", false);

        // then
        then(actual).isEqualTo(expected);
        var body = """
                {"schema_id":"S1","tag":"role","support_revocation":false}""";
        then(acapy.call("organization", "POST", "/credential-definitions").body()).isEqualTo(body);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("id at the top", "{\"credential_definition_id\": \"D1\"}", "D1"),
                Arguments.of("id under sent", "{\"sent\": {\"credential_definition_id\": \"D2\"}}", "D2")
        );
    }

    @DisplayName("T2. WHEN post fails, THEN fails with what to rebuild")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, Reply reply, Fail expected) {
        // given
        acapy.on("organization", "POST", "/credential-definitions", reply);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.post("S1", "role", false));

        // then
        then(actual).hasMessage(expected.getMessage());
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("from a previous ledger", new Reply(400, WALLET_MISMATCH), Fail.ofCredDefFromPreviousLedger("organization")),
                Arguments.of("private key not in the wallet", new Reply(400, KEY_MISSING), Fail.ofCredDefKeyNotInWallet("organization")),
                Arguments.of("any other error", new Reply(500, "{\"detail\": \"boom\"}"), Fail.ofCredDefFailed(500, "{\"detail\": \"boom\"}")),
                Arguments.of("no id in the reply", Reply.ok("{\"txn\": {}}"), Fail.ofNoCredDefId("{\"txn\": {}}"))
        );
    }

    @DisplayName("T3. WHEN created, THEN filters by schema and issuer and returns the ids")
    @Test
    void test3() {
        // given
        acapy.on("organization", "GET", "/credential-definitions/created", Reply.ok("{\"credential_definition_ids\": [\"D1\"]}"));

        // when
        var actual = target.created("S1", "DidO");

        // then
        then(actual).containsExactly("D1");
        var query = acapy.call("organization", "GET", "/credential-definitions/created").query();
        then(query).isEqualTo(Map.of("schema_id", "S1", "issuer_did", "DidO"));
    }

    @DisplayName("T4. WHEN get, THEN the credential definition only if it is on the ledger")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test4(String name, Reply reply, boolean expected) {
        // given
        acapy.on("organization", "GET", "/credential-definitions/D1", reply);

        // when
        var actual = target.get("D1");

        // then
        then(actual.isPresent()).isEqualTo(expected);
    }

    private static Stream<Arguments> test4() {
        return Stream.of(
                Arguments.of("on the ledger", Reply.ok("{\"credential_definition\": {\"id\": \"D1\"}}"), true),
                Arguments.of("unknown: 200 with null", Reply.ok("{\"credential_definition\": null}"), false),
                Arguments.of("not found", new Reply(404, "{}"), false)
        );
    }
}
