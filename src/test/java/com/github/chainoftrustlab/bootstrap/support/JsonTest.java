package com.github.chainoftrustlab.bootstrap.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. JsonTest.")
class JsonTest {

    @DisplayName("T1. WHEN texts of a JSON-LD value")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, JsonNode node, List<String> expected) {
        // when
        var actual = Json.texts(node);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("one item", json("\"A\""), List.of("A")),
                Arguments.of("a list", json("[\"A\", \"B\"]"), List.of("A", "B")),
                Arguments.of("missing", json("{}").path("missing"), List.of()),
                Arguments.of("null", json("null"), List.of())
        );
    }

    @DisplayName("T2. WHEN firstText")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, JsonNode node, String expected) {
        // when
        var actual = Json.firstText(node, "/id", "/sent/id");

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("first pointer", json("{\"id\": \"A\", \"sent\": {\"id\": \"B\"}}"), "A"),
                Arguments.of("second pointer", json("{\"sent\": {\"id\": \"B\"}}"), "B"),
                Arguments.of("empty text skipped", json("{\"id\": \"\", \"sent\": {\"id\": \"B\"}}"), "B"),
                Arguments.of("none", json("{}"), "")
        );
    }

    @DisplayName("T3. GIVEN key-value pairs, WHEN obj, THEN an object with the keys in this order")
    @Test
    void test3() {
        // when
        var actual = Json.obj("b", 1, "a", List.of("x"), "c", Json.obj("d", true));

        // then
        then(actual.toString()).isEqualTo("{\"b\":1,\"a\":[\"x\"],\"c\":{\"d\":true}}");
    }

    private static JsonNode json(String text) {
        return Data.parse(text, JsonNode.class);
    }
}
