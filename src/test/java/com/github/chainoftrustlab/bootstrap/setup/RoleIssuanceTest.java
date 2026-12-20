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
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.REPOSITORY;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RoleIssuanceTest.")
class RoleIssuanceTest {
    private static final String ROOT = "setup/RoleIssuanceTest";
    private static final Did ISSUER_DID = new Did("DidO");

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Progress.OnLedger onLedger;
    private final RoleIssuance target = RoleIssuance.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        var actors = new ArrayList<Actor>();
        actors.add(Agents.actor(acapy, Role.ORGANIZATION_ISSUER, ISSUER_DID.id()));
        var issuerConnections = new LinkedHashMap<Did, String>();
        var holders = new ArrayList<Role>();
        holders.add(Role.RELEASE_CUSTODIAN);
        holders.addAll(Role.ACTORS);
        for (var role : holders) {
            var actor = Agents.actor(acapy, role, "Did%s".formatted(role.agent()));
            actors.add(actor);
            issuerConnections.put(actor.did(), "c-%s".formatted(role.agent()));
            acapy.connected(role.agent(), Map.of(ISSUER_DID, "c-organization"));
            holds(actor, role == Role.RELEASE_CUSTODIAN ? REPOSITORY : "");
        }
        acapy.connected("organization", issuerConnections);
        onLedger = new Progress.OnLedger(
                Agents.context(acapy, outputDir, "organization"),
                Agents.actors(actors.toArray(Actor[]::new)),
                new LedgerSetup.Result(ISSUER_DID, "S1", "DidO:3:CL:1:role", "DidR:3:CL:1:role", false)
        );
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN every holder connected and holding its role credential, WHEN run, THEN writes the repository first, then the actors")
    @Test
    void test1() throws IOException {
        // when
        var actual = target.run(onLedger);

        // then
        then(actual.ledger()).isEqualTo(onLedger.ledger());
        then(acapy.calls("organization", "POST", "/issue-credential-2.0/send-offer")).isEmpty();
        var written = Data.parse(Files.readString(outputDir.resolve("role-credentials.json")), JsonNode.class);
        then(written.path("credentials").findValuesAsText("agent"))
                .containsExactly("repository", "maintainer", "gatekeeper", "build", "test", "publish", "deploy");
        then(written.path("credentials").findValuesAsText("connection_id"))
                .containsExactly("c-repository", "c-maintainer", "c-gatekeeper", "c-build", "c-test", "c-publish", "c-deploy");
        then(written.path("credentials").path(0).path("json_ld").path("scope").asText()).isEqualTo(REPOSITORY);
        then(written.path("credentials").path(1).path("json_ld").path("scope").asText()).isEmpty();
    }

    @DisplayName("T2. GIVEN the repository holds a Release Custodian credential that names no repository, WHEN run, THEN fails naming the scope")
    @Test
    void test2() {
        // given
        holds(onLedger.actors().custodian(), "");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(onLedger));

        // then
        then(actual).hasMessage(Fail.ofUnexpectedValues(
                "repository holds an AnonCreds Release Custodian credential",
                List.of("scope is \"\", expected %s".formatted(REPOSITORY))
        ).getMessage());
    }

    @DisplayName("T3. GIVEN an actor holds a credential that names the repository, WHEN run, THEN fails: the organization's names none")
    @Test
    void test3() {
        // given
        holds(onLedger.actors().of(Role.BUILDER), REPOSITORY);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(onLedger));

        // then
        then(actual).hasMessage(Fail.ofUnexpectedValues(
                "build holds an AnonCreds Builder credential",
                List.of("scope is %s, expected \"\"".formatted(REPOSITORY))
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
        var credentialSubject = ((ObjectNode) jsonLd.path("cred_value").path("credentialSubject"))
                .put("id", actor.did().sov())
                .put("role", role.term())
                .put("type", role.actorType().term());
        if (!scope.isEmpty()) credentialSubject.put("scope", scope);

        acapy.on(role.agent(), "GET", "/credentials", Reply.ok("{\"results\": [%s]}".formatted(anoncreds)));
        acapy.on(role.agent(), "POST", "/credentials/w3c", Reply.ok("{\"results\": [%s]}".formatted(jsonLd)));
    }
}
