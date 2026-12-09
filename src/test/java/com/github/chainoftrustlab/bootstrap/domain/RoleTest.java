package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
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
                Arguments.of(Role.DEPLOY_GATE, "DeployGate"),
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
                Arguments.of("deploy", Role.DEPLOY_GATE),
                Arguments.of("project", Role.RELEASE_CUSTODIAN)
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

    @DisplayName("T4. WHEN ISSUANCE_ORDER, THEN every role but the Organization Issuer once, the people first and the project agent last")
    @Test
    void test4() {
        // when
        var actual = Role.ISSUANCE_ORDER;

        // then
        then(actual).containsExactly(
                Role.AUTHORIZED_MAINTAINER,
                Role.RELEASE_APPROVER,
                Role.BUILDER,
                Role.TESTER,
                Role.PUBLISHER,
                Role.DEPLOY_GATE,
                Role.RELEASE_CUSTODIAN
        );
        then(actual).hasSize(Role.values().length - 1);
    }
}
