package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.REPOSITORY;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RepositoryIssuanceTest.")
class RepositoryIssuanceTest {
    private static final String ROOT = "setup/RepositoryIssuanceTest";
    private static final String REPOSITORY_CRED_DEF = "DidRepository:3:CL:1:role";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Progress.Connected connected;
    private final RepositoryIssuance target = RepositoryIssuance.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        var actors = new ArrayList<Actor>();
        actors.add(Agents.actor(acapy, Role.RELEASE_CUSTODIAN, "DidRepository"));
        var actorSideConnectionIds = new LinkedHashMap<Role, String>();
        var repositorySideConnectionIds = new LinkedHashMap<Role, String>();
        for (var role : Role.ACTORS) {
            var actor = Agents.actor(acapy, role, "Did%s".formatted(role.agent()));
            actors.add(actor);
            actorSideConnectionIds.put(role, "c-%s".formatted(role.agent()));
            repositorySideConnectionIds.put(role, "r-%s".formatted(role.agent()));
            holds(actor, REPOSITORY);
        }
        connected = new Progress.Connected(
                Agents.context(acapy, outputDir, "organization"),
                Agents.actors(actors.toArray(Actor[]::new)),
                new LedgerSetup.Result(new Did("DidO"), "S1", "DidO:3:CL:1:role", REPOSITORY_CRED_DEF, false),
                actorSideConnectionIds,
                repositorySideConnectionIds
        );
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN every actor holds the repository's role credential, WHEN run, THEN writes them and hands on the actors' connections")
    @Test
    void test1() throws IOException {
        // when
        var actual = target.run(connected);

        // then
        then(actual.actorSideConnectionIds()).isEqualTo(connected.actorSideConnectionIds());
        then(acapy.calls("repository", "POST", "/issue-credential-2.0/send-offer")).isEmpty();
        then(acapy.call("build", "GET", "/credentials").query().get("wql")).contains(REPOSITORY_CRED_DEF);
        var written = Data.parse(Files.readString(outputDir.resolve("repository-role-credentials.json")), JsonNode.class);
        then(written.path("issuer_did").asText()).isEqualTo("DidRepository");
        then(written.path("cred_def_id").asText()).isEqualTo(REPOSITORY_CRED_DEF);
        then(written.path("credentials").findValuesAsText("agent"))
                .containsExactly("maintainer", "gatekeeper", "build", "test", "publish", "deploy");
        then(written.path("credentials").findValuesAsText("connection_id"))
                .containsExactly("r-maintainer", "r-gatekeeper", "r-build", "r-test", "r-publish", "r-deploy");
        then(written.path("credentials").findValuesAsText("scope")).containsOnly(REPOSITORY);
    }

    @DisplayName("T2. GIVEN an actor holds a repository credential that names no repository, WHEN run, THEN fails naming the scope")
    @Test
    void test2() {
        // given
        holds(connected.actors().of(Role.TESTER), "");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(connected));

        // then
        then(actual).hasMessage(Fail.ofUnexpectedValues(
                "test holds an AnonCreds Tester credential",
                List.of("scope is \"\", expected %s".formatted(REPOSITORY))
        ).getMessage());
    }

    private void holds(Actor actor, String scope) {
        var role = actor.role();
        var anoncreds = Data.read("%s/anoncreds.json".formatted(ROOT), ObjectNode.class);
        ((ObjectNode) anoncreds.path("attrs"))
                .put("role", role.anoncreds())
                .put("holder_did", actor.did().sov())
                .put("scope", scope);
        var jsonLd = Data.read("%s/json-ld.json".formatted(ROOT), ObjectNode.class);
        ((ObjectNode) jsonLd.path("cred_value").path("credentialSubject"))
                .put("id", actor.did().sov())
                .put("role", role.term())
                .put("type", role.actorType().term());

        acapy.on(role.agent(), "GET", "/credentials", Reply.ok("{\"results\": [%s]}".formatted(anoncreds)));
        acapy.on(role.agent(), "POST", "/credentials/w3c", Reply.ok("{\"results\": [%s]}".formatted(jsonLd)));
    }
}
