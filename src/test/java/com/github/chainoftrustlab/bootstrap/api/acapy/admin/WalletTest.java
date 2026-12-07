package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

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


@DisplayName("UT. WalletTest.")
class WalletTest {
    private StubAcaPy acapy;
    private Wallet target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").wallet();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN didPublic")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, String reply, String expected) {
        // given
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok(reply));

        // when
        var actual = target.didPublic();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("a public DID", "{\"result\": {\"did\": \"DidO\", \"verkey\": \"V1\"}}", "DidO"),
                Arguments.of("no public DID", "{\"result\": null}", "")
        );
    }
}
