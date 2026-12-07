package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. W3cRecordTest.")
class W3cRecordTest {

    @DisplayName("T1. WHEN issuerId")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, String json, String expected) {
        // given
        var target = Data.parse(json, W3cRecord.class);

        // when
        var actual = target.issuerId();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("issuer as an object", "{\"cred_value\": {\"issuer\": {\"id\": \"did:sov:I\"}}}", "did:sov:I"),
                Arguments.of("issuer as a DID", "{\"cred_value\": {\"issuer\": \"did:sov:J\"}}", "did:sov:J"),
                Arguments.of("no issuer", "{\"cred_value\": {}}", "")
        );
    }

    @DisplayName("T2. GIVEN an empty record, WHEN read, THEN the record id is \"\" and the subject is missing")
    @Test
    void test2() {
        // when
        var actual = Data.parse("{}", W3cRecord.class);

        // then
        then(actual.recordId()).isEqualTo("");
        then(actual.subject().isMissingNode()).isTrue();
    }
}
