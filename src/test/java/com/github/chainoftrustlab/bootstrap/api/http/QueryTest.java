package com.github.chainoftrustlab.bootstrap.api.http;

import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. QueryTest.")
class QueryTest {

    @DisplayName("T1. WHEN of")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, String[] keyValues, String expected) {
        // when
        var actual = Query.of(keyValues);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("no pairs", pairs(), ""),
                Arguments.of("one pair", pairs("did", "Abc"), "?did=Abc"),
                Arguments.of("pairs in order", pairs("b", "2", "a", "1"), "?b=2&a=1"),
                Arguments.of("space as %20, not +", pairs("alias", "x y"), "?alias=x%20y"),
                Arguments.of("JSON value encoded", pairs("wql", "{\"k\":1}"), "?wql=%7B%22k%22%3A1%7D"),
                Arguments.of("null value left out", pairs("a", null, "b", "1"), "?b=1"),
                Arguments.of("only null values", pairs("a", null), "")
        );
    }

    private static String[] pairs(String... keyValues) {
        return keyValues;
    }
}
