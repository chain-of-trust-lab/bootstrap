package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. RecordedTest.")
class RecordedTest {

    @DisplayName("T1. WHEN newest")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, List<Connection> records, Optional<String> expected) {
        // when
        var actual = Recorded.newest(records.stream()).map(Connection::connectionId);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("no records", List.of(), Optional.empty()),
                Arguments.of("one record", List.of(connection("a", "1")), Optional.of("a")),
                Arguments.of("latest created_at", List.of(connection("a", "2"), connection("b", "3"), connection("c", "1")), Optional.of("b")),
                Arguments.of("the last one wins a tie", List.of(connection("a", "2"), connection("b", "1"), connection("c", "2")), Optional.of("c"))
        );
    }

    private static Connection connection(String id, String createdAt) {
        return new Connection(id, "active", "", createdAt);
    }
}
