package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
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
    private static final String ROLE_CREDENTIAL = """
            {"record_id": "w-build", "cred_value": {
                "type": ["VerifiableCredential", "RoleCredential"],
                "issuer": "did:sov:DidO",
                "credentialSubject": {"id": "did:sov:DidBuild", "role": "Builder"}
            }}""";
    private static final String ROLE_REQUEST = """
            {"pres_ex_id": "p1", "state": "request-received", "created_at": "1", "by_format": {"pres_request": {"dif": {
                "presentation_definition": {"input_descriptors": [{"id": "role", "schema": [
                    {"uri": "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential"}
                ]}]}
            }}}}""";

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private final RoleRegistration target = RoleRegistration.INSTANCE;

    private final List<String> projectHolds = new ArrayList<>();
    private final List<String> buildRecords = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("build", "POST", "/credentials/w3c", Reply.ok("{\"results\": [%s]}".formatted(ROLE_CREDENTIAL)));
        acapy.on("project", "POST", "/credentials/w3c", _ -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", projectHolds))));
        acapy.on("build", "GET", RECORDS, call -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", buildRecords.stream()
                .filter(r -> !call.query().containsKey("state") || r.contains("\"state\": \"%s\"".formatted(call.query().get("state"))))
                .toList()))));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the project agent holds the role from the current issuer_did, WHEN run, THEN skips it, even after a change")
    @Test
    void test1() {
        // given
        projectHolds.add(ROLE_CREDENTIAL);

        // when
        var actual = target.run(connected(true));

        // then
        then(actual).isInstanceOf(Progress.Registered.class);
        then(acapy.calls("build", "GET", RECORDS)).isEmpty();
    }

    @DisplayName("T2. GIVEN the role is not registered and the issuer_did changed, WHEN run, THEN fails: repository-controller trusts the old one")
    @Test
    void test2() {
        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(connected(true)));

        // then
        then(actual).hasMessage(Fail.ofIssuerDidChanged("project").getMessage());
    }

    @DisplayName("T3. GIVEN a role request, WHEN run, THEN presents the role credential signed with the agent's DID")
    @Test
    void test3() {
        // given
        buildRecords.add(ROLE_REQUEST);
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), _ -> {
            projectHolds.add(ROLE_CREDENTIAL);
            return Reply.ok("{}");
        });

        // when
        target.run(connected(false));

        // then
        var presentation = acapy.call("build", "POST", "%s/p1/send-presentation".formatted(RECORDS)).body();
        then(presentation).isEqualTo("{\"dif\":{\"issuer_id\":\"did:sov:DidBuild\",\"record_ids\":{\"role\":[\"w-build\"]}}}");
    }

    private Progress.Connected connected(boolean issuerDidChanged) {
        var context = acapy.context(outputDir, "organization", "build", "project");
        var ledger = new LedgerSetup.Result(new Did("DidO"), "S1", "D1", issuerDidChanged);
        var actors = acapy.actors(
                acapy.actor(Role.ORGANIZATION_ISSUER, "DidO"),
                acapy.actor(Role.BUILDER, "DidBuild"),
                acapy.actor(Role.RELEASE_CUSTODIAN, "DidProject")
        );
        var connectionIds = new LinkedHashMap<Role, String>();
        connectionIds.put(Role.BUILDER, "c1");
        return new Progress.Connected(context, actors, ledger, connectionIds);
    }
}
