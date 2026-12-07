package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. PresExRecordTest.")
class PresExRecordTest {

    @DisplayName("T1. WHEN roleDescriptor")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, PresExRecord target, Optional<String> expected) {
        // when
        var actual = target.roleDescriptor();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("one RoleCredential descriptor", record("role.json"), Optional.of("role")),
                Arguments.of("one descriptor of another type", record("other.json"), Optional.empty()),
                Arguments.of("two RoleCredential descriptors", record("two.roles.json"), Optional.empty()),
                Arguments.of("no request", Data.parse("{}", PresExRecord.class), Optional.empty())
        );
    }

    @DisplayName("T2. WHEN rejection")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, String json, String expected) {
        // given
        var target = Data.parse(json, PresExRecord.class);

        // when
        var actual = target.rejection();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("error message", "{\"state\": \"abandoned\", \"error_msg\": \"signed by another DID\"}", "signed by another DID"),
                Arguments.of("no error message", "{\"state\": \"abandoned\"}", "no reason given")
        );
    }

    private static PresExRecord record(String file) {
        return Data.read("api/acapy/dto/PresExRecordTest/%s".formatted(file), PresExRecord.class);
    }
}
