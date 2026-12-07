package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. LedgerTest.")
class LedgerTest {
    private StubAcaPy acapy;
    private Ledger target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").ledger();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN didVerkey, THEN the verkey only if the DID is on the ledger")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, Reply reply, Optional<String> expected) {
        // given
        acapy.on("organization", "GET", "/ledger/did-verkey", reply);

        // when
        var actual = target.didVerkey("DidO");

        // then
        then(actual).isEqualTo(expected);
        then(acapy.call("organization", "GET", "/ledger/did-verkey").query()).isEqualTo(Map.of("did", "DidO"));
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("on the ledger", Reply.ok("{\"verkey\": \"V1\"}"), Optional.of("V1")),
                Arguments.of("verkey null", Reply.ok("{\"verkey\": null}"), Optional.empty()),
                Arguments.of("not found", new Reply(404, "{}"), Optional.empty())
        );
    }
}
