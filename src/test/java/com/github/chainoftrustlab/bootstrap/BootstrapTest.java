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
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenThrownBy;

@DisplayName("IT. BootstrapTest.")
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
        // when
        var first = catchThrowableOfType(Fail.class, () -> run(config));
        var second = run(config);
        var third = run(config);

        // then
        then(first).hasMessageContaining("had no or another issuer_did before this run");
        then(count(second, "  roles presented")).as(second).isEqualTo(6);
        then(count(second, "  role registered")).as(second).isEqualTo(6);
        then(third).doesNotContain("requested", "offer sent", "presented");
        then(count(third, "  indy credential exists")).as(third).isEqualTo(13);
        then(count(third, "  ld_proof credential exists")).as(third).isEqualTo(13);

        var fromOrganization = read("role-credentials.json");
        then(fromOrganization.path("issuer_did").asText()).isEqualTo("DidOrganization");
        then(fromOrganization.path("credentials").size()).isEqualTo(7);
        var repository = fromOrganization.path("credentials").path(0);
        then(repository.path("agent").asText()).isEqualTo("repository");
        then(repository.path("json_ld").path("role").asText()).isEqualTo("ReleaseCustodian");
        then(repository.path("json_ld").path("scope").asText()).isEqualTo("https://github.com/chain-of-trust-lab/rest-api");
        var deploy = fromOrganization.path("credentials").path(6);
        then(deploy.path("agent").asText()).isEqualTo("deploy");
        then(deploy.path("anoncreds").path("role").asText()).isEqualTo("Deployer");
        then(deploy.path("anoncreds").path("scope").asText()).isEmpty();
        then(deploy.path("json_ld").path("role").asText()).isEqualTo("Deployer");
        then(deploy.path("json_ld").path("type").asText()).isEqualTo("Service");
        then(deploy.path("json_ld").path("scope").asText()).isEmpty();

        var fromRepository = read("repository-role-credentials.json");
        then(fromRepository.path("issuer_did").asText()).isEqualTo("DidRepository");
        then(fromRepository.path("cred_def_id").asText()).isEqualTo("DidRepository:3:CL:1:role");
        then(fromRepository.path("credentials").size()).isEqualTo(6);
        var gatekeeper = fromRepository.path("credentials").path(1);
        then(gatekeeper.path("agent").asText()).isEqualTo("gatekeeper");
        then(gatekeeper.path("json_ld").path("type").asText()).isEqualTo("Human");
        then(gatekeeper.path("anoncreds").path("scope").asText()).isEqualTo("https://github.com/chain-of-trust-lab/rest-api");
        then(gatekeeper.path("json_ld").path("scope").asText()).isEqualTo("https://github.com/chain-of-trust-lab/rest-api");

        then(read("repository-connections.json").path("connections").size()).isEqualTo(6);
        var ledgerIds = read("ledger-ids.json");
        then(ledgerIds.path("cred_def_id").asText()).isEqualTo("DidOrganization:3:CL:1:role");
        then(ledgerIds.path("repository_cred_def_id").asText()).isEqualTo("DidRepository:3:CL:1:role");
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
        then(count(output, "  ld_proof credential exists")).as(output).isEqualTo(13);
    }

    private JsonNode read(String name) throws IOException {
        return Json.MAPPER.readTree(outputDir.resolve(name).toFile());
    }

    private static int count(String text, String line) {
        return (int) text.lines()
                .filter(line::equals)
                .count();
    }

    private static String run(Config config) {
        var original = System.out;
        var printed = new ByteArrayOutputStream();
        System.setOut(new PrintStream(printed, true, StandardCharsets.UTF_8));
        try {
            Main.run(config, new VirtualTime());
        } finally {
            System.setOut(original);
            original.print(printed.toString(StandardCharsets.UTF_8));
        }
        return printed.toString(StandardCharsets.UTF_8);
    }
}
