package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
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
    private static final String BOTH_PRESENTED = """
            {"dif":{"issuer_id":"did:sov:DidBuild","record_ids":{"organization":["w-organization"],"repository":["w-repository"]}}}""";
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

    private final List<String> repositoryHolds = new ArrayList<>();
    private final List<String> buildRecords = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        var context = Agents.context(acapy, time, outputDir, "organization", "build", "repository");
        var holder = Agents.actor(acapy, Role.BUILDER, "DidBuild");
        var repository = Agents.actor(acapy, Role.RELEASE_CUSTODIAN, "DidRepository");
        target = new RolePresentation(context, holder, repository, new Did("DidO"), "c1");
        acapy.on("repository", "POST", "/credentials/w3c", _ -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", repositoryHolds))));
        acapy.on("build", "GET", RECORDS, call -> Reply.ok("{\"results\": [%s]}".formatted(String.join(",", buildRecords.stream()
                .filter(r -> !call.query().containsKey("state") || r.contains("\"state\": \"%s\"".formatted(call.query().get("state"))))
                .toList()))));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN what the repository agent holds, WHEN registered, THEN whether it holds both of the holder's role credentials")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, List<String> holds, boolean expected) {
        // given
        repositoryHolds.addAll(holds);

        // when
        var actual = target.registered();

        // then
        then(actual).isEqualTo(expected);
        then(acapy.calls("repository", "POST", "/credentials/w3c"))
                .isNotEmpty()
                .allSatisfy(call -> then(call.body()).isEqualTo("{\"subject_ids\":[\"did:sov:DidBuild\"]}"));
    }

    private static Stream<Arguments> test1() {
        var fromAnotherIssuer = FROM_ORGANIZATION.replace("did:sov:DidO", "did:sov:DidX");
        return Stream.of(
                Arguments.of("both", List.of(FROM_ORGANIZATION, FROM_REPOSITORY), true),
                Arguments.of("nothing", List.of(), false),
                Arguments.of("only the organization's", List.of(FROM_ORGANIZATION), false),
                Arguments.of("only the repository's", List.of(FROM_REPOSITORY), false),
                Arguments.of("the repository's and one from another issuer", List.of(fromAnotherIssuer, FROM_REPOSITORY), false)
        );
    }

    @DisplayName("T2. GIVEN a role request and another request, WHEN run, THEN answers only the role request, with the holder's DID")
    @Test
    void test2() {
        // given
        buildRecords.addAll(List.of(ROLE_REQUEST, OTHER_REQUEST));
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), _ -> {
            repositoryHolds.addAll(List.of(FROM_ORGANIZATION, FROM_REPOSITORY));
            return Reply.ok("{}");
        });

        // when
        thenCode(this::run).doesNotThrowAnyException();

        // then
        var presentation = acapy.call("build", "POST", "%s/p1/send-presentation".formatted(RECORDS)).body();
        then(presentation).isEqualTo(BOTH_PRESENTED);
        then(acapy.calls("build", "POST", "%s/p2/send-presentation".formatted(RECORDS))).isEmpty();
    }

    @DisplayName("T3. GIVEN the repository agent registers the role at the third check, WHEN run, THEN presents on every check until then")
    @Test
    void test3() {
        // given
        buildRecords.add(ROLE_REQUEST);
        var presentations = new ArrayList<String>();
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), call -> {
            presentations.add(call.body());
            if (presentations.size() == 2) repositoryHolds.addAll(List.of(FROM_ORGANIZATION, FROM_REPOSITORY));
            return Reply.ok("{}");
        });

        // when
        run();

        // then
        then(presentations).hasSize(2);
        then(time.elapsed()).isEqualTo(Duration.ofSeconds(6));
    }

    @DisplayName("T4. GIVEN the repository agent never holds the role, WHEN run, THEN fails with the newest outcome")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test4(String name, List<String> records, String expectedOutcome) {
        // given
        buildRecords.addAll(records);
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), Reply.ok("{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, this::run);

        // then
        var expected = Fail.ofRoleNotRegistered("repository", "Builder", "build", 180, expectedOutcome, acapy.domain());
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

    @DisplayName("T5. GIVEN a descriptor that names another issuer, WHEN run, THEN presents nothing for it, so repository-controller rejects it")
    @Test
    void test5() {
        // given
        buildRecords.add(ROLE_REQUEST.replace("did:sov:DidRepository", "did:sov:DidX"));
        acapy.on("build", "POST", "%s/p1/send-presentation".formatted(RECORDS), _ -> {
            repositoryHolds.addAll(List.of(FROM_ORGANIZATION, FROM_REPOSITORY));
            return Reply.ok("{}");
        });

        // when
        run();

        // then
        var presentation = acapy.call("build", "POST", "%s/p1/send-presentation".formatted(RECORDS)).body();
        then(presentation).isEqualTo("""
                {"dif":{"issuer_id":"did:sov:DidBuild","record_ids":{"organization":["w-organization"]}}}""");
    }

    private void run() {
        target.run(Data.parse(FROM_ORGANIZATION, W3cRecord.class), Data.parse(FROM_REPOSITORY, W3cRecord.class));
    }
}
