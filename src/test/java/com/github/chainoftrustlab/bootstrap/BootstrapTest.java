package com.github.chainoftrustlab.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import com.github.chainoftrustlab.bootstrap.testing.VirtualTime;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenThrownBy;


/// The whole bootstrap against {@link FakeAcaPy}: no real agent is involved.
@DisplayName("IT. BootstrapTest.")
@ExtendWith(VirtualTime.class)
class BootstrapTest {
    @TempDir
    Path outputDir;
    FakeAcaPy acapy;
    Config config;

    @BeforeEach
    void start() throws IOException {
        acapy = new FakeAcaPy();
        var keys = new TreeMap<String, String>();
        FakeAcaPy.AGENTS.forEach(a -> keys.put(a, FakeAcaPy.key(a)));
        config = new Config("ledger.test:%d".formatted(acapy.port()), "test:%d".formatted(acapy.port()), outputDir, keys);
    }

    @AfterEach
    void stop() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN new agents, WHEN run three times, THEN issues everything, registers the roles, then reuses everything")
    @Test
    void test1() throws IOException {
        // when: the first run issues everything, then stops because project-controller trusts no issuer_did yet
        var first = catchThrowableOfType(Fail.class, () -> run(config));
        var second = run(config);
        var third = run(config);

        // then
        then(first).hasMessageContaining("had no or another issuer_did before this run");
        then(count(second, "  role presented")).as(second).isEqualTo(6);
        then(count(second, "  role registered")).as(second).isEqualTo(6);
        then(third).doesNotContain("requested", "offer sent", "presented");
        then(count(third, "  indy credential exists")).as(third).isEqualTo(7);
        then(count(third, "  ld_proof credential exists")).as(third).isEqualTo(7);

        var credentials = read("role-credentials.json");
        then(credentials.path("issuer_did").asText()).isEqualTo("DidOrganization");
        then(credentials.path("credentials").size()).isEqualTo(7);
        var deploy = credentials.path("credentials").path(5);
        then(deploy.path("agent").asText()).isEqualTo("deploy");
        then(deploy.path("anoncreds").path("role").asText()).isEqualTo("Deploy Gate");
        then(deploy.path("json_ld").path("role").asText()).isEqualTo("DeployGate");
        then(deploy.path("json_ld").path("type").asText()).isEqualTo("Service");
        then(read("project-connections.json").path("connections").size()).isEqualTo(6);
        then(read("ledger-ids.json").path("cred_def_id").asText()).isEqualTo("DidOrganization:3:CL:1:role");
    }

    @DisplayName("T2. GIVEN a bootstrapped network and a recreated agent, WHEN run, THEN replaces the connections it no longer knows")
    @Test
    void test2() {
        // given
        thenThrownBy(() -> run(config)).isInstanceOf(Fail.class);
        run(config);
        acapy.forgetConnections("maintainer");

        // when
        var output = run(config);

        // then
        then(output).contains("  removed 1 stale connection(s): maintainer does not know them (recreated?)");
        then(count(output, "  ld_proof credential exists")).as(output).isEqualTo(7);
    }

    private JsonNode read(String name) throws IOException {
        return Json.MAPPER.readTree(outputDir.resolve(name).toFile());
    }

    private static int count(String text, String line) {
        return (int) text.lines()
                .filter(line::equals)
                .count();
    }

    /// runs the bootstrap and returns what it printed
    private static String run(Config config) {
        var original = System.out;
        var printed = new ByteArrayOutputStream();
        System.setOut(new PrintStream(printed, true, StandardCharsets.UTF_8));
        try {
            Main.run(config);
        } finally {
            System.setOut(original);
            original.print(printed.toString(StandardCharsets.UTF_8));
        }
        return printed.toString(StandardCharsets.UTF_8);
    }
}
