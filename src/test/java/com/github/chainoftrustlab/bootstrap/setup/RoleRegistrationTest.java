package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RoleRegistrationTest.")
class RoleRegistrationTest {
    private static final String RECORDS = "/present-proof-2.0/records";
    private static final String FROM_ORGANIZATION = """
            {"record_id": "w-organization", "cred_value": {
                "type": ["VerifiableCredential", "RoleCredential"],
                "issuer": "did:sov:DidO",
                "credentialSubject": {"id": "did:sov:DidBuild", "role": "Builder"}
            }}""";
    private static final String FROM_REPOSITORY = """
            {"record_id": "w-repository", "cred_value": {
                "type": ["VerifiableCredential", "RoleCredential"],
                "issuer": "did:sov:DidRepository",
                "credentialSubject": {"id": "did:sov:DidBuild", "role": "Builder", "scope": "https://github.com/chain-of-trust-lab/rest-api"}
            }}""";
    private static final String ROLE_REQUEST = """
            {"pres_ex_id": "p1", "state": "request-received", "created_at": "1", "by_format": {"pres_request": {"dif": {
                "presentation_definition": {"input_descriptors": [
                    {"id": "organization", "schema": [{"uri": "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential"}],
                     "constraints": {"fields": [{"path": ["$.issuer"], "filter": {"const": "did:sov:DidO"}}]}},
                    {"id": "repository", "schema": [{"uri": "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential"}],
                     "constraints": {"fields": [{"path": ["$.issuer"], "filter": {"const": "did:sov:DidRepository"}}]}}
                ]}
            }}}}""";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private final RoleRegistration target = RoleRegistration.INSTANCE;

    private final List<String> repositoryHolds = new ArrayList<>();
    private final List<String> buildRecords = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("build", "POST", "/credentials/w3c", Reply.ok("{\"results\": [%s,%s]}".formatted(FROM_ORGANIZATION, FROM_REPOSITORY)));
        acapy.on("repository", "POST", "/credentials/w3c", _ -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", repositoryHolds))));
        acapy.on("build", "GET", RECORDS, call -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", buildRecords.stream()
                .filter(r -> !call.query().containsKey("state") || r.contains("\"state\": \"%s\"".formatted(call.query().get("state"))))
                .toList()))));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the repository agent holds both role credentials, WHEN run, THEN skips it, even after an issuer_did change")
    @Test
    void test1() {
        // given
        repositoryHolds.addAll(List.of(FROM_ORGANIZATION, FROM_REPOSITORY));

        // when
        var actual = target.run(issued(true));

        // then
        then(actual).isInstanceOf(Progress.Registered.class);
        then(acapy.calls("build", "GET", RECORDS)).isEmpty();
    }

    @DisplayName("T2. GIVEN the role is not registered and the issuer_did changed, WHEN run, THEN fails: repository-controller trusts the old one")
    @Test
    void test2() {
        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(issued(true)));

        // then
        then(actual).hasMessage(Fail.ofIssuerDidChanged("repository").getMessage());
    }

    @DisplayName("T3. GIVEN a role request, WHEN run, THEN presents both role credentials, signed with the agent's DID")
    @Test
    void test3() {
        // given
        buildRecords.add(ROLE_REQUEST);
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), _ -> {
            repositoryHolds.addAll(List.of(FROM_ORGANIZATION, FROM_REPOSITORY));
            return Reply.ok("{}");
        });

        // when
        target.run(issued(false));

        // then
        var presentation = acapy.call("build", "POST", "%s/p1/send-presentation".formatted(RECORDS)).body();
        then(presentation).isEqualTo("""
                {"dif":{"issuer_id":"did:sov:DidBuild","record_ids":{"organization":["w-organization"],"repository":["w-repository"]}}}""");
    }

    private Progress.RepositoryIssued issued(boolean issuerDidChanged) {
        var context = Agents.context(acapy, outputDir, "organization", "build", "repository");
        var ledger = new LedgerSetup.Result(new Did("DidO"), "S1", "D1", "D2", issuerDidChanged);
        var actors = Agents.actors(
                Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO"),
                Agents.actor(acapy, Role.BUILDER, "DidBuild"),
                Agents.actor(acapy, Role.RELEASE_CUSTODIAN, "DidRepository")
        );
        var actorSideConnectionIds = new LinkedHashMap<Role, String>();
        actorSideConnectionIds.put(Role.BUILDER, "c1");
        return new Progress.RepositoryIssued(context, actors, ledger, actorSideConnectionIds);
    }
}
