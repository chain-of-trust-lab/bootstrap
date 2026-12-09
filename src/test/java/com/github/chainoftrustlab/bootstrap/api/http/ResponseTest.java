package com.github.chainoftrustlab.bootstrap.api.http;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.io.IOException;
import java.net.ConnectException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. ResponseTest.")
class ResponseTest {

    @DisplayName("T1. WHEN ok and reached")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, Response target, boolean expectedOk, boolean expectedReached) {
        // when
        var actualOk = target.ok();
        var actualReached = target.reached();

        // then
        then(actualOk).isEqualTo(expectedOk);
        then(actualReached).isEqualTo(expectedReached);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("200", new Response(200, "{}"), true, true),
                Arguments.of("201", new Response(201, "{}"), false, true),
                Arguments.of("401", new Response(401, "{}"), false, true),
                Arguments.of("unreachable", Response.unreachable(new ConnectException("refused")), false, false)
        );
    }

    @DisplayName("T2. GIVEN a body that is not JSON, WHEN json, THEN fails with the body")
    @Test
    void test2() {
        // given
        var target = new Response(200, "<html>");

        // when
        var actual = catchThrowableOfType(Fail.class, target::json);

        // then
        then(actual).hasMessage(Fail.ofNotJson("<html>").getMessage());
    }

    @DisplayName("T3. GIVEN a server that does not answer, WHEN send, THEN unreachable with the reason in the body")
    @Test
    void test3() throws IOException {
        // given
        int closedPort;
        try (var socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:%d/status".formatted(closedPort)))
                .timeout(Duration.ofSeconds(5))
                .build();

        // when
        var actual = Response.send(request);

        // then
        then(actual.reached()).isFalse();
        then(actual.body()).contains("ConnectException");
    }
}
