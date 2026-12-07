package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. ConnectionTest.")
class ConnectionTest {

    @DisplayName("T1. GIVEN a snake_case record with unknown fields, WHEN read, THEN the components are filled")
    @Test
    void test1() {
        // given
        var json = """
                {"connection_id": "c1", "state": "completed", "their_did": "did:sov:X", "created_at": "1", "extra": 1}""";

        // when
        var actual = Data.parse(json, Connection.class);

        // then
        then(actual).isEqualTo(new Connection("c1", "completed", "did:sov:X", "1"));
    }

    @DisplayName("T2. GIVEN an empty record, WHEN read, THEN every component is \"\"")
    @Test
    void test2() {
        // when
        var actual = Data.parse("{}", Connection.class);

        // then
        then(actual).isEqualTo(new Connection("", "", "", ""));
    }

    @DisplayName("T3. WHEN active and usable, by state")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test3(String state, boolean active, boolean usable) {
        // given
        var target = new Connection("c1", state, "", "");

        // when, then
        then(target.active()).isEqualTo(active);
        then(target.usable()).isEqualTo(usable);
    }

    private static Stream<Arguments> test3() {
        return Stream.of(
                Arguments.of("completed", true, true),
                Arguments.of("active", true, true),
                Arguments.of("request-sent", false, true),
                Arguments.of("", false, true),
                Arguments.of("abandoned", false, false),
                Arguments.of("error", false, false)
        );
    }

    @DisplayName("T4. WHEN isWith a public DID")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test4(String theirDid, boolean expected) {
        // given
        var target = new Connection("c1", "active", theirDid, "");

        // when
        var actual = target.isWith(new Did("X"));

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test4() {
        return Stream.of(
                Arguments.of("did:sov:X", true),
                Arguments.of("X", true),
                Arguments.of("did:sov:Y", false),
                Arguments.of("", false)
        );
    }
}
