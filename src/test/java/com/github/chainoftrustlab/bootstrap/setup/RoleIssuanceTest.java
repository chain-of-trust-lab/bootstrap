package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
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

@DisplayName("UT. RoleIssuanceTest.")
class RoleIssuanceTest {
    private static final String ROOT = "setup/RoleIssuanceTest";
    private static final Did ISSUER_DID = new Did("DidO");

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private final RoleIssuance target = RoleIssuance.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN every actor connected and holding its role credential, WHEN run, THEN writes one entry per role in issuance order")
    @Test
    void test1() throws IOException {
        // given
        var actors = new ArrayList<Actor>();
        actors.add(acapy.actor(Role.ORGANIZATION_ISSUER, ISSUER_DID.id()));
        var issuerConnections = new LinkedHashMap<Did, String>();
        for (var role : Role.ISSUANCE_ORDER) {
            var actor = acapy.actor(role, "Did%s".formatted(role.agent()));
            actors.add(actor);
            issuerConnections.put(actor.did(), "c-%s".formatted(role.agent()));
            acapy.connected(role.agent(), Map.of(ISSUER_DID, "c-organization"));
            holds(actor);
        }
        acapy.connected("organization", issuerConnections);
        var onLedger = new Progress.OnLedger(
                acapy.context(outputDir, "organization"),
                acapy.actors(actors.toArray(Actor[]::new)),
                new LedgerSetup.Result(ISSUER_DID, "S1", "DidO:3:CL:1:role", false)
        );

        // when
        var actual = target.run(onLedger);

        // then
        then(actual.ledger()).isEqualTo(onLedger.ledger());
        then(acapy.calls("organization", "POST", "/issue-credential-2.0/send-offer")).isEmpty();
        var written = Data.parse(Files.readString(outputDir.resolve("role-credentials.json")), JsonNode.class);
        then(written.path("credentials").findValuesAsText("agent"))
                .containsExactly("maintainer", "approver", "build", "test", "deliver", "deploy", "project");
        then(written.path("credentials").findValuesAsText("connection_id"))
                .containsExactly("c-maintainer", "c-approver", "c-build", "c-test", "c-deliver", "c-deploy", "c-project");
    }

    private void holds(Actor actor) {
        var role = actor.role();
        var anoncreds = Data.read("%s/anoncreds.json".formatted(ROOT), ObjectNode.class);
        ((ObjectNode) anoncreds.path("attrs"))
                .put("role", role.anoncreds())
                .put("holder_did", actor.did().sov());
        var jsonLd = Data.read("%s/json-ld.json".formatted(ROOT), ObjectNode.class);
        ((ObjectNode) jsonLd.path("cred_value").path("credentialSubject"))
                .put("id", actor.did().sov())
                .put("role", role.term())
                .put("type", role.actorType().term());

        acapy.on(role.agent(), "GET", "/credentials", Reply.ok("{\"results\": [%s]}".formatted(anoncreds)));
        acapy.on(role.agent(), "POST", "/credentials/w3c", Reply.ok("{\"results\": [%s]}".formatted(jsonLd)));
    }
}
