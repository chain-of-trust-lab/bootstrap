package com.github.chainoftrustlab.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The whole bootstrap against {@link FakeAcaPy}: no real agent is involved.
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
        config = new Config("ledger.test:" + acapy.port(), "test:" + acapy.port(), outputDir, keys);
    }

    @AfterEach
    void stop() {
        acapy.close();
    }

    @Test
    void bootstrapsThenReusesEverything() throws IOException {
        // first run: issues everything, then stops because project-controller trusts no issuer_did yet
        var first = assertThrows(Fail.class, () -> run(config));
        assertTrue(first.getMessage().contains("had no or another issuer_did before this run"), first.getMessage());

        var second = run(config);
        assertEquals(6, count(second, "  role presented"), second);
        assertEquals(6, count(second, "  role registered"), second);

        var third = run(config);
        assertFalse(third.contains("requested") || third.contains("offer sent") || third.contains("presented"), third);
        assertEquals(7, count(third, "  indy credential exists"), third);
        assertEquals(7, count(third, "  ld_proof credential exists"), third);

        var credentials = read("role-credentials.json");
        assertEquals("DidOrganization", credentials.path("issuer_did").asText());
        assertEquals(7, credentials.path("credentials").size());
        var deploy = credentials.path("credentials").path(5);
        assertEquals("deploy", deploy.path("agent").asText());
        assertEquals("Deploy Gate", deploy.path("anoncreds").path("role").asText());
        assertEquals("DeployGate", deploy.path("json_ld").path("role").asText());
        assertEquals("Service", deploy.path("json_ld").path("type").asText());
        assertEquals(6, read("project-connections.json").path("connections").size());
        assertEquals("DidOrganization:3:CL:1:role", read("ledger-ids.json").path("cred_def_id").asText());
    }

    @Test
    void replacesConnectionsARecreatedAgentNoLongerKnows() {
        assertThrows(Fail.class, () -> run(config));
        run(config);

        acapy.forgetConnections("maintainer");
        var output = run(config);
        assertTrue(output.contains("  removed 1 stale connection(s): maintainer does not know them (recreated?)"), output);
        assertEquals(7, count(output, "  ld_proof credential exists"), output);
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
