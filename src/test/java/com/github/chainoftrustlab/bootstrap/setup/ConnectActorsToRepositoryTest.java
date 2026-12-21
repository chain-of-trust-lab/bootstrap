package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.github.chainoftrustlab.bootstrap.testing.Agents.VERIFIED;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. ConnectActorsToRepositoryTest.")
class ConnectActorsToRepositoryTest {
    private static final Did REPOSITORY_DID = new Did("DidRepository");

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private final ConnectActorsToRepository target = ConnectActorsToRepository.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN every actor connected to the repository agent, WHEN run, THEN hands on both sides' ids and writes them in order")
    @Test
    void test1() throws IOException {
        // given
        var actors = new ArrayList<Actor>();
        var repositoryConnections = new LinkedHashMap<Did, String>();
        for (var role : Role.ACTORS) {
            var actor = Agents.actor(acapy, VERIFIED, role, "Did%s".formatted(role.agent()));
            actors.add(actor);
            acapy.connected(role.agent(), Map.of(REPOSITORY_DID, "c-%s".formatted(role.agent())));
            repositoryConnections.put(actor.did(), "r-%s".formatted(role.agent()));
        }
        acapy.connected("repository", repositoryConnections);
        var issuer = Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO");
        var custodian = Agents.actor(acapy, VERIFIED, Role.RELEASE_CUSTODIAN, REPOSITORY_DID.id());
        var targetAppActors = Agents.targetApp(VERIFIED, custodian, actors.toArray(Actor[]::new));
        var shared = new Progress.LedgerPrepared(
                Agents.context(acapy, outputDir), issuer, new PrepareLedger.Result(new Did("DidO"), "S1", "D1", false));
        var issued = new Progress.OrganizationRolesIssued(new Progress.RepositoryPrepared(shared, targetAppActors, "D2"), null);

        // when
        var actual = target.run(issued);
        issued.app().shared().context().repositoryConnections().write(List.of(actual.connections()));

        // then
        then(actual.actorSideConnectionIds()).containsExactly(
                Map.entry(Role.AUTHORIZED_MAINTAINER, "c-maintainer"),
                Map.entry(Role.GATEKEEPER, "c-gatekeeper"),
                Map.entry(Role.BUILDER, "c-build"),
                Map.entry(Role.TESTER, "c-test"),
                Map.entry(Role.PUBLISHER, "c-publish"),
                Map.entry(Role.DEPLOYER, "c-deploy")
        );
        then(actual.repositorySideConnectionIds()).containsExactly(
                Map.entry(Role.AUTHORIZED_MAINTAINER, "r-maintainer"),
                Map.entry(Role.GATEKEEPER, "r-gatekeeper"),
                Map.entry(Role.BUILDER, "r-build"),
                Map.entry(Role.TESTER, "r-test"),
                Map.entry(Role.PUBLISHER, "r-publish"),
                Map.entry(Role.DEPLOYER, "r-deploy")
        );
        var written = Data.parse(Files.readString(outputDir.resolve("repository-connections.json")), JsonNode.class);
        then(written.path("target_apps").properties()).hasSize(1);
        var verified = written.path("target_apps").path("app-verified");
        then(verified.path("repository").asText()).isEqualTo(VERIFIED.repository());
        then(verified.path("repository_agent").asText()).isEqualTo("repository.verified");
        then(verified.path("repository_did").asText()).isEqualTo(REPOSITORY_DID.id());
        then(verified.findValuesAsText("agent").getFirst()).isEqualTo("maintainer.verified");
        then(verified.findValuesAsText("connection_id"))
                .containsExactly("c-maintainer", "c-gatekeeper", "c-build", "c-test", "c-publish", "c-deploy");
    }

    @DisplayName("T2. GIVEN the repository agent does not show an actor's connection, WHEN run, THEN fails naming both")
    @Test
    void test2() {
        // given
        var repository = Agents.actor(acapy, VERIFIED, Role.RELEASE_CUSTODIAN, REPOSITORY_DID.id());
        var builder = Agents.actor(acapy, VERIFIED, Role.BUILDER, "DidBuild");
        var abandoned = """
                {"connection_id": "r-old", "state": "abandoned", "their_did": "did:sov:DidBuild", "created_at": "1"}""";
        acapy.on("repository", "GET", "/connections", Reply.ok("{\"results\": [%s]}".formatted(abandoned)));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> Connector.accepted(repository, builder));

        // then
        then(actual).hasMessage(Fail.ofNoAcceptedConnection("repository.verified", "build.verified").getMessage());
    }

    @DisplayName("T3. GIVEN an actor not connected yet, WHEN run, THEN it requests the connection with the alias repository")
    @Test
    void test3() {
        // given
        var builderConnections = new ArrayList<String>();
        var repositoryConnections = new ArrayList<String>();
        var builder = Agents.actor(acapy, VERIFIED, Role.BUILDER, "DidBuild");
        var custodian = Agents.actor(acapy, VERIFIED, Role.RELEASE_CUSTODIAN, REPOSITORY_DID.id());
        acapy.on("build", "GET", "/connections", _ -> connections(builderConnections));
        acapy.on("repository", "GET", "/connections", _ -> connections(repositoryConnections));
        acapy.on("build", "POST", "/didexchange/create-request", _ -> {
            builderConnections.add(connection("c1", REPOSITORY_DID));
            repositoryConnections.add(connection("r1", builder.did()));
            return Reply.ok("{}");
        });
        var issuer = Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO");
        var targetAppActors = Agents.targetApp(VERIFIED, custodian, builder);
        var shared = new Progress.LedgerPrepared(
                Agents.context(acapy, outputDir), issuer, new PrepareLedger.Result(new Did("DidO"), "S1", "D1", false));
        var issued = new Progress.OrganizationRolesIssued(new Progress.RepositoryPrepared(shared, targetAppActors, "D2"), null);

        // when
        target.run(issued);

        // then
        then(acapy.call("build", "POST", "/didexchange/create-request").query())
                .containsEntry("their_public_did", REPOSITORY_DID.sov())
                .containsEntry("alias", "repository");
    }

    private static String connection(String id, Did theirDid) {
        return "{\"connection_id\": \"%s\", \"state\": \"active\", \"their_did\": \"%s\", \"created_at\": \"1\"}".formatted(id, theirDid.sov());
    }

    private static Reply connections(List<String> connections) {
        return Reply.ok("{\"results\": [%s]}".formatted(String.join(",", connections)));
    }
}
