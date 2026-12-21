package com.github.chainoftrustlab.bootstrap.config;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. ConfigTest.")
class ConfigTest {
    private static final String[] OPTIONS = {
            "--ledger-host", "l:9000", "--agents-domain", "d", "--output-dir", "o"
    };

    @DisplayName("T1. GIVEN the options and the keys on stdin, WHEN read, THEN the config holds them, keys sorted by agent")
    @Test
    void test1() {
        // given
        var stdin = stdin("{\"organization\": \"secret-2\", \"build.verified\": \"secret-1\"}");

        // when
        var actual = Config.read(OPTIONS, stdin);

        // then
        then(actual.ledgerHost()).isEqualTo("l:9000");
        then(actual.agentsDomain()).isEqualTo("d");
        then(actual.outputDir()).isEqualTo(Path.of("o"));
        then(List.copyOf(actual.adminKeys().keySet())).isEqualTo(List.of("build.verified", "organization"));
    }

    @DisplayName("T2. GIVEN admin keys, WHEN toString, THEN no key is shown")
    @Test
    void test2() {
        // given
        var target = Config.read(OPTIONS, stdin("{\"build.verified\": \"secret-1\"}"));

        // when
        var actual = target.toString();

        // then
        then(actual).doesNotContain("secret");
    }

    @DisplayName("T3. WHEN read with wrong options, THEN fails with the usage")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test3(String name, String[] args) {
        // when
        var actual = catchThrowableOfType(Fail.class, () -> Config.read(args, stdin("{}")));

        // then
        then(actual).hasMessage(Fail.ofUsage().getMessage());
    }

    private static Stream<Arguments> test3() {
        return Stream.of(
                Arguments.of("no options", new String[]{}),
                Arguments.of("an option missing", new String[]{"--ledger-host", "l"}),
                Arguments.of("an option without value", new String[]{"--ledger-host", "l", "--agents-domain", "d", "--output-dir"}),
                Arguments.of("an option twice", new String[]{"--ledger-host", "l", "--agents-domain", "d", "--output-dir", "o",
                        "--output-dir", "p"}),
                Arguments.of("an unknown option", new String[]{"--ledger-host", "l", "--agents-domain", "d", "--output-dir", "o",
                        "--x", "y"})
        );
    }

    @DisplayName("T4. GIVEN stdin that is not a JSON object, WHEN read, THEN fails without showing the input")
    @Test
    void test4() {
        // given
        var stdin = stdin("not json secret");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> Config.read(OPTIONS, stdin));

        // then
        then(actual).hasMessage(Fail.ofMissingAdminKeys().getMessage());
        then(actual.getMessage()).doesNotContain("secret");
    }

    private static InputStream stdin(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
