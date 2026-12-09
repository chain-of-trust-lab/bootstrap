package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.testing.VirtualTime;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenCode;

@DisplayName("UT. RolePresentationTest.")
class RolePresentationTest {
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
    private static final String OTHER_REQUEST = """
            {"pres_ex_id": "p2", "state": "request-received", "created_at": "2", "by_format": {"pres_request": {"dif": {
                "presentation_definition": {"input_descriptors": [{"id": "other", "schema": [
                    {"uri": "https://example.org#OtherCredential"}
                ]}]}
            }}}}""";

    private final VirtualTime time = new VirtualTime();

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private RolePresentation target;

    private final List<String> projectHolds = new ArrayList<>();
    private final List<String> buildRecords = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        var context = acapy.context(time, outputDir, "organization", "build", "project");
        var holder = acapy.actor(Role.BUILDER, "DidBuild");
        var custodian = acapy.actor(Role.RELEASE_CUSTODIAN, "DidProject");
        target = new RolePresentation(context, holder, custodian, new Did("DidO"), "c1");
        acapy.on("project", "POST", "/credentials/w3c", _ -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", projectHolds))));
        acapy.on("build", "GET", RECORDS, call -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", buildRecords.stream()
                .filter(r -> !call.query().containsKey("state") || r.contains("\"state\": \"%s\"".formatted(call.query().get("state"))))
                .toList()))));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN what the project agent holds, WHEN registered, THEN whether it holds the holder's role")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, List<String> holds, boolean expected) {
        // given
        projectHolds.addAll(holds);

        // when
        var actual = target.registered();

        // then
        then(actual).isEqualTo(expected);
        then(acapy.call("project", "POST", "/credentials/w3c").body()).isEqualTo("{\"subject_ids\":[\"did:sov:DidBuild\"]}");
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("the role credential", List.of(ROLE_CREDENTIAL), true),
                Arguments.of("nothing", List.of(), false),
                Arguments.of("one from another issuer", List.of(ROLE_CREDENTIAL.replace("did:sov:DidO", "did:sov:DidX")), false)
        );
    }

    @DisplayName("T2. GIVEN a role request and another request, WHEN run, THEN answers only the role request, with the holder's DID")
    @Test
    void test2() {
        // given
        buildRecords.addAll(List.of(ROLE_REQUEST, OTHER_REQUEST));
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), _ -> {
            projectHolds.add(ROLE_CREDENTIAL);
            return Reply.ok("{}");
        });

        // when
        thenCode(() -> target.run(credential())).doesNotThrowAnyException();

        // then
        var presentation = acapy.call("build", "POST", "%s/p1/send-presentation".formatted(RECORDS)).body();
        then(presentation).isEqualTo("{\"dif\":{\"issuer_id\":\"did:sov:DidBuild\",\"record_ids\":{\"role\":[\"w-build\"]}}}");
        then(acapy.calls("build", "POST", "%s/p2/send-presentation".formatted(RECORDS))).isEmpty();
    }

    @DisplayName("T3. GIVEN the project agent registers the role at the third check, WHEN run, THEN presents on every check until then")
    @Test
    void test3() {
        // given
        buildRecords.add(ROLE_REQUEST);
        var presentations = new ArrayList<String>();
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), call -> {
            presentations.add(call.body());
            if (presentations.size() == 2) projectHolds.add(ROLE_CREDENTIAL);
            return Reply.ok("{}");
        });

        // when
        target.run(credential());

        // then
        then(presentations).hasSize(2);
        then(time.elapsed()).isEqualTo(Duration.ofSeconds(6));
    }

    @DisplayName("T4. GIVEN the project agent never holds the role, WHEN run, THEN fails with the newest outcome")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test4(String name, List<String> records, String expectedOutcome) {
        // given
        buildRecords.addAll(records);
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), Reply.ok("{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(credential()));

        // then
        var expected = Fail.ofRoleNotRegistered("project", "Builder", "build", 180, expectedOutcome, acapy.domain());
        then(actual).hasMessage(expected.getMessage());
    }

    private static Stream<Arguments> test4() {
        var rejected = "{\"pres_ex_id\": \"p0\", \"state\": \"abandoned\", \"error_msg\": \"signed by another DID\", \"created_at\": \"0\"}";
        return Stream.of(
                Arguments.of("a rejection says more than a newer request", List.of(rejected, ROLE_REQUEST), "rejected: signed by another DID"),
                Arguments.of("only a request", List.of(ROLE_REQUEST), "last request request-received"),
                Arguments.of("no request", List.of(), "no request received")
        );
    }

    private static W3cRecord credential() {
        return Data.parse(ROLE_CREDENTIAL, W3cRecord.class);
    }
}
