package com.github.chainoftrustlab.bootstrap.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenCode;


@DisplayName("UT. CheckTest.")
class CheckTest {

    @DisplayName("T1. GIVEN fields with unexpected values, WHEN orFail, THEN fails with all of them at once")
    @Test
    void test1() {
        // given
        var target = new Check()
                .equal("role", "Tester", "Builder")
                .equal("scope", "s", "s")
                .present("issued_at", "")
                .startsWith("proof.verificationMethod", "did:sov:X#1", "did:sov:Y#");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.orFail("build holds a credential"));

        // then
        var expected = """
                build holds a credential with unexpected values: role is Tester, expected Builder; issued_at is missing; \
                proof.verificationMethod is did:sov:X#1, expected did:sov:Y#...""";
        then(actual).hasMessage(expected);
    }

    @DisplayName("T2. GIVEN fields with the expected values, WHEN orFail, THEN does not fail")
    @Test
    void test2() {
        // given
        var target = new Check()
                .equal("role", "Builder", "Builder")
                .present("issued_at", "2025-01-01T00:00:00Z")
                .startsWith("proof.verificationMethod", "did:sov:X#1", "did:sov:X#");

        // when, then
        thenCode(() -> target.orFail("never")).doesNotThrowAnyException();
    }

    @DisplayName("T3. GIVEN an empty value where another is expected, WHEN orFail, THEN quotes the empty value")
    @Test
    void test3() {
        // given
        var target = new Check().equal("scope", "", "https://github.com/chain-of-trust-lab/app-verified");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.orFail("repository holds a credential"));

        // then
        then(actual).hasMessage("""
                repository holds a credential with unexpected values: scope is "", expected https://github.com/chain-of-trust-lab/app-verified""");
    }
}
