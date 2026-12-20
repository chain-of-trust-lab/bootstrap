package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.EnumSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. RoleTest.")
class RoleTest {

    @DisplayName("T1. WHEN term, THEN the AnonCreds role without spaces")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(Role target, String expected) {
        // when
        var actual = target.term();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of(Role.DEPLOYER, "Deployer"),
                Arguments.of(Role.GATEKEEPER, "Gatekeeper"),
                Arguments.of(Role.BUILDER, "Builder"),
                Arguments.of(Role.RELEASE_CUSTODIAN, "ReleaseCustodian")
        );
    }

    @DisplayName("T2. WHEN of an agent, THEN the role it holds")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String agent, Role expected) {
        // when
        var actual = Role.of(agent);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("organization", Role.ORGANIZATION_ISSUER),
                Arguments.of("maintainer", Role.AUTHORIZED_MAINTAINER),
                Arguments.of("gatekeeper", Role.GATEKEEPER),
                Arguments.of("publish", Role.PUBLISHER),
                Arguments.of("deploy", Role.DEPLOYER),
                Arguments.of("repository", Role.RELEASE_CUSTODIAN)
        );
    }

    @DisplayName("T3. GIVEN an agent without a role, WHEN of, THEN fails")
    @Test
    void test3() {
        // when
        var actual = catchThrowableOfType(Fail.class, () -> Role.of("ledger"));

        // then
        then(actual).hasMessage(Fail.ofNoRoleForAgent("ledger").getMessage());
    }

    @DisplayName("T4. WHEN ACTORS, THEN every role but the two issuers once, the humans first")
    @Test
    void test4() {
        // when
        var actual = Role.ACTORS;

        // then
        then(actual).containsExactly(
                Role.AUTHORIZED_MAINTAINER,
                Role.GATEKEEPER,
                Role.BUILDER,
                Role.TESTER,
                Role.PUBLISHER,
                Role.DEPLOYER
        );
        then(actual).doesNotContain(Role.ORGANIZATION_ISSUER, Role.RELEASE_CUSTODIAN);
    }

    @DisplayName("T5. WHEN actorType, THEN humans hold the Maintainer and Gatekeeper roles and services every other")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @EnumSource(Role.class)
    void test5(Role target) {
        // when
        var actual = target.actorType();

        // then
        var humans = EnumSet.of(Role.AUTHORIZED_MAINTAINER, Role.GATEKEEPER);
        then(actual).isEqualTo(humans.contains(target) ? ActorType.HUMAN : ActorType.SERVICE);
    }
}
