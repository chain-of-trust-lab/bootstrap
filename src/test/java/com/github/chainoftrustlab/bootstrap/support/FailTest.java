package com.github.chainoftrustlab.bootstrap.support;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. FailTest.")
class FailTest {

    @DisplayName("T1. WHEN a factory builds a failure, THEN its message has the values in place")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, Fail target, String expected) {
        // when
        var actual = target.getMessage();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("call failed", Fail.ofCallFailed("build", "GET /connections", 500, "boom"),
                        "build: GET /connections failed (500): boom"),
                Arguments.of("timeout", Fail.ofTimeout(180, "connection from organization to build"),
                        "timed out after 180s waiting for connection from organization to build"),
                Arguments.of("unexpected values", Fail.ofUnexpectedValues("build holds a credential", List.of("a is 1", "b is missing")),
                        "build holds a credential with unexpected values: a is 1; b is missing"),
                Arguments.of("DID not on the ledger, with the hint", Fail.ofDidNotOnLedger("organization", "DidO"),
                        Expected.DID_NOT_ON_LEDGER),
                Arguments.of("issuer_did changed, agent named twice", Fail.ofIssuerDidChanged("project"),
                        Expected.ISSUER_DID_CHANGED),
                Arguments.of(
                        "role not registered, six values",
                        Fail.ofRoleNotRegistered("project", "Builder", "build", 180, "no request received", "lab.example"),
                        Expected.ROLE_NOT_REGISTERED
                ),
                Arguments.of("missing admin keys, with the usage", Fail.ofMissingAdminKeys(),
                        Expected.MISSING_ADMIN_KEYS)
        );
    }

    // the multi-line messages, written out as the operator reads them
    private static final class Expected {
        private static final String DID_NOT_ON_LEDGER = """
                organization DID DidO not found on the ledger through the agent.
                Agents keep the genesis and wallet of the ledger they started with: after a ledger rebuild,
                recreate the agents (./destroy.sh 03.agents && ./create.sh 03.agents) and run the bootstrap again.""";

        private static final String ISSUER_DID_CHANGED = """
                04.bootstrap/ledger-ids.json had no or another issuer_did before this run, so the project agent's controller \
                does not trust the organization yet.
                Run ./create.sh 03.agents, which replaces the project agent with the new issuer_did, then run the bootstrap \
                again.""";

        private static final String ROLE_NOT_REGISTERED = """
                project did not register the Builder role of build within 180s (no request received).
                Check project-controller on the project agent: ssh ec2-user@project.lab.example journalctl -u project-controller.
                It trusts the issuer_did that 04.bootstrap/ledger-ids.json had when ./create.sh 03.agents last created the \
                project agent.""";

        private static final String MISSING_ADMIN_KEYS = """
                expected the admin API keys on stdin, as a JSON object by agent name
                usage: java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
                with the admin API keys on stdin, as a JSON object by agent name: {"organization": "<key>", ...}
                """;
    }
}
