package com.github.chainoftrustlab.bootstrap.domain;

import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. DidTest.")
class DidTest {
    private final Did target = new Did("Abc");

    @DisplayName("T1. WHEN sov and toString, THEN did:sov:<id> and the bare id")
    @Test
    void test1() {
        // when, then
        then(target.sov()).isEqualTo("did:sov:Abc");
        then(target.toString()).isEqualTo("Abc");
    }

    @DisplayName("T2. WHEN matches")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, String did, boolean expected) {
        // when
        var actual = target.matches(did);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("bare id", "Abc", true),
                Arguments.of("as did:sov", "did:sov:Abc", true),
                Arguments.of("other method", "did:indy:Abc", false),
                Arguments.of("other id", "did:sov:Abd", false)
        );
    }
}
