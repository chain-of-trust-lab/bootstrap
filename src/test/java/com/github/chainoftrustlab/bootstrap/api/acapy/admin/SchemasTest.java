package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.List;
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


@DisplayName("UT. SchemasTest.")
class SchemasTest {
    private StubAcaPy acapy;
    private Schemas target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").schemas();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN post, THEN sends the schema and returns its id")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, String reply, String expected) {
        // given
        acapy.on("organization", "POST", "/schemas", Reply.ok(reply));

        // when
        var actual = target.post("RoleCredential", "1.0", List.of("role", "scope"));

        // then
        then(actual).isEqualTo(expected);
        var body = """
                {"schema_name":"RoleCredential","schema_version":"1.0","attributes":["role","scope"]}""";
        then(acapy.call("organization", "POST", "/schemas").body()).isEqualTo(body);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("id at the top", "{\"schema_id\": \"S1\"}", "S1"),
                Arguments.of("id under sent", "{\"sent\": {\"schema_id\": \"S2\"}}", "S2")
        );
    }

    @DisplayName("T2. GIVEN a reply without a schema id, WHEN post, THEN fails")
    @Test
    void test2() {
        // given
        acapy.on("organization", "POST", "/schemas", Reply.ok("{\"txn\": {}}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.post("RoleCredential", "1.0", List.of("role")));

        // then
        var expected = Fail.ofNoSchemaId(Json.obj("txn", Json.obj()));
        then(actual).hasMessage(expected.getMessage());
    }

    @DisplayName("T3. WHEN created, THEN filters by issuer, name and version and returns the ids")
    @Test
    void test3() {
        // given
        acapy.on("organization", "GET", "/schemas/created", Reply.ok("{\"schema_ids\": [\"S1\", \"S2\"]}"));

        // when
        var actual = target.created("DidO", "RoleCredential", "1.0");

        // then
        then(actual).containsExactly("S1", "S2");
        var query = Map.of("schema_issuer_did", "DidO", "schema_name", "RoleCredential", "schema_version", "1.0");
        then(acapy.call("organization", "GET", "/schemas/created").query()).isEqualTo(query);
    }

    @DisplayName("T4. WHEN get, THEN the schema only if it is on the ledger")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test4(String name, Reply reply, boolean expected) {
        // given
        acapy.on("organization", "GET", "/schemas/S1", reply);

        // when
        var actual = target.get("S1");

        // then
        then(actual.isPresent()).isEqualTo(expected);
    }

    private static Stream<Arguments> test4() {
        return Stream.of(
                Arguments.of("on the ledger", Reply.ok("{\"schema\": {\"id\": \"S1\"}}"), true),
                Arguments.of("schema null", Reply.ok("{\"schema\": null}"), false),
                Arguments.of("not found", new Reply(404, "{}"), false)
        );
    }
}
