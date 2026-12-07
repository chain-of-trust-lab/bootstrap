package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. ServerTest.")
class ServerTest {
    private StubAcaPy acapy;
    private Server target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").server();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN status, THEN returns the status as it is, with the agent's API key sent")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, Reply reply, int expected) {
        // given
        acapy.on("organization", "GET", "/status", reply);

        // when
        var actual = target.status();

        // then
        then(actual.status()).isEqualTo(expected);
        then(acapy.call("organization", "GET", "/status").apiKey()).isEqualTo("key-organization");
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("ready", Reply.ok("{}"), 200),
                Arguments.of("API key rejected", new Reply(401, "{}"), 401),
                Arguments.of("starting", new Reply(503, "{}"), 503)
        );
    }

    @DisplayName("T2. WHEN statusConfig, THEN returns the config")
    @Test
    void test2() {
        // given
        acapy.on("organization", "GET", "/status/config", Reply.ok("{\"config\": {\"debug.auto_store_credential\": true}}"));

        // when
        var actual = target.statusConfig();

        // then
        then(actual.path("debug.auto_store_credential").asBoolean()).isTrue();
    }
}
