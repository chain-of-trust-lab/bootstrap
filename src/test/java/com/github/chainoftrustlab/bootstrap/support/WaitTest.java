package com.github.chainoftrustlab.bootstrap.support;

import com.github.chainoftrustlab.bootstrap.testing.VirtualTime;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. WaitTest.")
class WaitTest {
    @RegisterExtension
    private final VirtualTime time = new VirtualTime();

    private final Wait target = new Wait(15, 3);

    @DisplayName("T1. WHEN until")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, int doneAtCheck, boolean expected, int expectedChecks, Duration expectedElapsed) {
        // given
        var checks = new AtomicInteger();
        BooleanSupplier done = () -> checks.incrementAndGet() >= doneAtCheck;

        // when
        var actual = target.until("something", done);

        // then
        then(actual).isEqualTo(expected);
        then(checks).hasValue(expectedChecks);
        then(time.elapsed()).isEqualTo(expectedElapsed);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("done at once: no sleep", 1, true, 1, Duration.ZERO),
                Arguments.of("done at the third check: two intervals", 3, true, 3, Duration.ofSeconds(6)),
                Arguments.of("done at the last check before the timeout", 6, true, 6, Duration.ofSeconds(15)),
                Arguments.of("never done: false after the timeout", Integer.MAX_VALUE, false, 7, Duration.ofSeconds(18))
        );
    }

    @DisplayName("T2. GIVEN something that is never done, WHEN require, THEN fails with the timeout")
    @Test
    void test2() {
        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.require("something", () -> false));

        // then
        then(actual).hasMessage(Fail.ofTimeout(15, "something").getMessage());
    }
}
