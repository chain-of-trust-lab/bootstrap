package com.github.chainoftrustlab.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.acapy.support.Json;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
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
    private static final String VERIFIED = "https://github.com/chain-of-trust-lab/app-verified";
    private static final String PEER = "https://github.com/chain-of-trust-lab/app-peer";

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

    @DisplayName("T1. GIVEN new agents of two target apps, WHEN run three times, THEN issues everything, registers the roles, then reuses everything")
    @Test
    void test1() throws IOException {
        // when
        var first = catchThrowableOfType(Fail.class, () -> run(config));
        var second = run(config);
        var third = run(config);

        // then
        then(first).hasMessageContaining("had no or another issuer_did before this run");
        then(count(second, "  roles presented")).as(second).isEqualTo(12);
        then(count(second, "  role registered")).as(second).isEqualTo(12);
        then(third).doesNotContain("requested", "offer sent", "presented");
        then(count(third, "  indy credential exists")).as(third).isEqualTo(26);
        then(count(third, "  ld_proof credential exists")).as(third).isEqualTo(26);

        var fromOrganization = read("role-credentials.json").path("target_apps");
        then(fromOrganization.properties()).extracting(Map.Entry::getKey).containsExactly("app-verified", "app-peer");
        var peer = fromOrganization.path("app-peer");
        then(peer.path("issuer_did").asText()).isEqualTo("DidOrganization");
        then(peer.path("credentials").size()).isEqualTo(7);
        var repository = peer.path("credentials").path(0);
        then(repository.path("agent").asText()).isEqualTo("repository.peer");
        then(repository.path("json_ld").path("role").asText()).isEqualTo("ReleaseCustodian");
        then(repository.path("json_ld").path("scope").asText()).isEqualTo(PEER);
        var deploy = peer.path("credentials").path(6);
        then(deploy.path("agent").asText()).isEqualTo("deploy.peer");
        then(deploy.path("anoncreds").path("role").asText()).isEqualTo("Deployer");
        then(deploy.path("anoncreds").path("scope").asText()).isEmpty();
        then(deploy.path("json_ld").path("role").asText()).isEqualTo("Deployer");
        then(deploy.path("json_ld").path("type").asText()).isEqualTo("Service");
        then(deploy.path("json_ld").path("scope").asText()).isEmpty();
        then(fromOrganization.path("app-verified").path("credentials").path(0).path("json_ld").path("scope").asText()).isEqualTo(VERIFIED);

        var fromRepository = read("repository-role-credentials.json").path("target_apps");
        var verified = fromRepository.path("app-verified");
        then(verified.path("issuer_did").asText()).isEqualTo("DidRepositoryVerified");
        then(verified.path("cred_def_id").asText()).isEqualTo("DidRepositoryVerified:3:CL:1:role");
        then(verified.path("credentials").size()).isEqualTo(6);
        var gatekeeper = verified.path("credentials").path(1);
        then(gatekeeper.path("agent").asText()).isEqualTo("gatekeeper.verified");
        then(gatekeeper.path("json_ld").path("type").asText()).isEqualTo("Human");
        then(gatekeeper.path("anoncreds").path("scope").asText()).isEqualTo(VERIFIED);
        then(gatekeeper.path("json_ld").path("scope").asText()).isEqualTo(VERIFIED);
        then(fromRepository.path("app-peer").path("issuer_did").asText()).isEqualTo("DidRepositoryPeer");
        then(fromRepository.path("app-peer").path("credentials").findValuesAsText("scope")).containsOnly(PEER);

        var connections = read("repository-connections.json").path("target_apps");
        then(connections.path("app-verified").path("repository_agent").asText()).isEqualTo("repository.verified");
        then(connections.path("app-peer").path("connections").findValuesAsText("agent")).allMatch(a -> a.endsWith(".peer")).hasSize(6);
        var ledgerIds = read("ledger-ids.json");
        then(ledgerIds.path("cred_def_id").asText()).isEqualTo("DidOrganization:3:CL:1:role");
        then(ledgerIds.path("target_apps").path("app-peer").path("repository_cred_def_id").asText())
                .isEqualTo("DidRepositoryPeer:3:CL:1:role");
    }

    @DisplayName("T2. GIVEN a bootstrapped network and a recreated agent, WHEN run, THEN replaces the connections it no longer knows")
    @Test
    void test2() {
        // given
        thenThrownBy(() -> run(config)).isInstanceOf(Fail.class);
        run(config);
        acapy.forgetConnections("maintainer.verified");

        // when
        var output = run(config);

        // then
        then(output).contains("  removed 1 stale connection(s): maintainer.verified does not know them (recreated?)");
        then(count(output, "  ld_proof credential exists")).as(output).isEqualTo(26);
    }

    @DisplayName("T3. GIVEN two target apps, WHEN run, THEN each repository agent is connected to the organization and its own actors only")
    @Test
    void test3() {
        // given
        thenThrownBy(() -> run(config)).isInstanceOf(Fail.class);

        // when
        run(config);

        // then
        then(acapy.connectedTo("repository.verified")).allMatch(a -> a.equals("organization") || a.endsWith(".verified")).hasSize(7);
        then(acapy.connectedTo("repository.peer")).allMatch(a -> a.equals("organization") || a.endsWith(".peer")).hasSize(7);
        then(acapy.connectedTo("organization")).hasSize(14);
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
