package com.github.chainoftrustlab.bootstrap.api.ledger;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. LedgerAdminTest.")
class LedgerAdminTest {
    private StubAcaPy server;
    private LedgerAdmin target;

    @BeforeEach
    void setup() {
        server = new StubAcaPy();
        target = new LedgerAdmin(server.host("ledger"));
    }

    @AfterEach
    void close() {
        server.close();
    }

    @DisplayName("T1. WHEN status, THEN the response as it is, without an API key")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, Reply reply, int expectedStatus) {
        // given
        server.on("ledger", "GET", "/status", reply);

        // when
        var actual = target.status();

        // then
        then(actual.status()).isEqualTo(expectedStatus);
        then(actual.body()).isEqualTo(reply.body());
        then(server.call("ledger", "GET", "/status").apiKey()).isNull();
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("ready", Reply.ok("{\"ready\": true}"), 200),
                Arguments.of("starting", new Reply(503, "{\"ready\": false}"), 503)
        );
    }
}
