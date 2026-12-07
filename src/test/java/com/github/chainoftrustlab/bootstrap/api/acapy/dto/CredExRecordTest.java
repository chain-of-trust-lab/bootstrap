package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. CredExRecordTest.")
class CredExRecordTest {

    @DisplayName("T1. GIVEN a record wrapped in cred_ex_record, WHEN read as a Result, THEN the record is unwrapped")
    @Test
    void test1() {
        // given
        var json = """
                {"cred_ex_record": {"cred_ex_id": "x1", "thread_id": "t1", "state": "done", "created_at": "1"}}""";

        // when
        var actual = Data.parse(json, CredExRecord.Result.class).credExRecord();

        // then
        then(actual.credExId()).isEqualTo("x1");
        then(actual.threadId()).isEqualTo("t1");
        then(actual.state()).isEqualTo("done");
    }

    @DisplayName("T2. GIVEN no cred_ex_record, WHEN read as a Result, THEN the record is NONE")
    @Test
    void test2() {
        // when
        var actual = Data.parse("{}", CredExRecord.Result.class).credExRecord();

        // then
        then(actual).isEqualTo(CredExRecord.NONE);
        then(actual.state()).isEqualTo("");
    }

    @DisplayName("T3. WHEN offers a format")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test3(String name, String json, boolean indy, boolean ldProof) {
        // given
        var target = Data.parse(json, CredExRecord.class);

        // when, then
        then(target.offers("indy")).isEqualTo(indy);
        then(target.offers("ld_proof")).isEqualTo(ldProof);
    }

    private static Stream<Arguments> test3() {
        return Stream.of(
                Arguments.of("indy offer", "{\"by_format\": {\"cred_offer\": {\"indy\": {}}}}", true, false),
                Arguments.of("ld_proof offer", "{\"by_format\": {\"cred_offer\": {\"ld_proof\": {}}}}", false, true),
                Arguments.of("no by_format", "{}", false, false)
        );
    }
}
