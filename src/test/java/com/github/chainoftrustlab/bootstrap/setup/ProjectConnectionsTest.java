package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. ProjectConnectionsTest.")
class ProjectConnectionsTest {
    private static final Did PROJECT_DID = new Did("DidProject");

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private final ProjectConnections target = ProjectConnections.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN every issuing actor connected to the project agent, WHEN run, THEN hands on and writes their connections in order")
    @Test
    void test1() throws IOException {
        // given
        var actors = new ArrayList<Actor>();
        actors.add(acapy.actor(Role.RELEASE_CUSTODIAN, PROJECT_DID.id()));
        var projectConnections = new LinkedHashMap<Did, String>();
        for (var role : Role.ISSUANCE_ORDER) {
            if (role == Role.RELEASE_CUSTODIAN) continue;
            var actor = acapy.actor(role, "Did%s".formatted(role.agent()));
            actors.add(actor);
            acapy.connected(role.agent(), Map.of(PROJECT_DID, "c-%s".formatted(role.agent())));
            projectConnections.put(actor.did(), "p-%s".formatted(role.agent()));
        }
        acapy.connected("project", projectConnections);
        var issued = new Progress.Issued(
                acapy.context(outputDir, "organization"),
                acapy.actors(actors.toArray(Actor[]::new)),
                new LedgerSetup.Result(new Did("DidO"), "S1", "D1", false)
        );

        // when
        var actual = target.run(issued);

        // then
        then(actual.connectionIds()).containsExactly(
                Map.entry(Role.AUTHORIZED_MAINTAINER, "c-maintainer"),
                Map.entry(Role.RELEASE_APPROVER, "c-approver"),
                Map.entry(Role.BUILDER, "c-build"),
                Map.entry(Role.TESTER, "c-test"),
                Map.entry(Role.PUBLISHER, "c-deliver"),
                Map.entry(Role.DEPLOY_GATE, "c-deploy")
        );
        var written = Data.parse(Files.readString(outputDir.resolve("project-connections.json")), JsonNode.class);
        then(written.findValuesAsText("connection_id"))
                .containsExactly("c-maintainer", "c-approver", "c-build", "c-test", "c-deliver", "c-deploy");
    }
}
