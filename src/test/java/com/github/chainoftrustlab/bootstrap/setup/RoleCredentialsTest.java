package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.support.Json;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.github.chainoftrustlab.acapy.support.Json.obj;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RoleCredentialsTest.")
class RoleCredentialsTest {
    private static final String ROOT = "setup/RoleCredentialsTest";
    private static final String REPOSITORY = "https://github.com/chain-of-trust-lab/app-verified";
    private static final String CRED_DEF = "DidO:3:CL:1:role";
    private static final String RECORDS = "/issue-credential-2.0/records";
    private static final String SEND_OFFER = "/issue-credential-2.0/send-offer";

    private StubAcaPy acapy;
    private Actor issuer;
    private Actor holder;
    private final RoleCredentials target = RoleCredentials.INSTANCE;

    private final List<String> anoncreds = new ArrayList<>();
    private final List<String> jsonLd = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        issuer = Agents.actor(acapy, Role.ORGANIZATION_ISSUER, "DidO");
        holder = Agents.actor(acapy, Role.BUILDER, "DidBuild");
        acapy.on("build", "GET", "/credentials", _ -> results(anoncreds));
        acapy.on("build", "POST", "/credentials/w3c", _ -> results(jsonLd));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the holder has both credentials, WHEN ensure, THEN returns them without an offer")
    @Test
    void test1() {
        // given
        anoncreds.add(Data.text("%s/anoncreds.json".formatted(ROOT)));
        jsonLd.add(Data.text("%s/json-ld.json".formatted(ROOT)));

        // when
        var actual = target.ensure(issuer, CRED_DEF, holder, "c1", Optional.empty(), new VirtualTime());

        // then
        then(actual.credentialId()).isEqualTo("r-build");
        then(actual.recordId()).isEqualTo("w-build");
        then(actual.actorType()).isEqualTo("Service");
        then(acapy.calls("organization", "POST", SEND_OFFER)).isEmpty();
        then(acapy.call("build", "GET", "/credentials").query().get("wql"))
                .isEqualTo("{\"cred_def_id\":\"%s\",\"attr::role::value\":\"Builder\"}".formatted(CRED_DEF));
    }

    @DisplayName("T2. GIVEN the holder has neither credential, WHEN ensure, THEN offers both over the connection and returns them")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, Optional<String> scope, String expectedScope, String expectedSubject) {
        // given
        var offers = new ArrayList<JsonNode>();
        acapy.on("organization", "POST", SEND_OFFER, call -> {
            var offer = Data.parse(call.body(), JsonNode.class);
            offers.add(offer);
            var indy = offer.path("filter").has("indy");
            (indy ? anoncreds : jsonLd).add(issued(indy, scope));
            return Reply.ok("{\"thread_id\": \"t%d\"}".formatted(offers.size()));
        });
        acapy.on("organization", "GET", RECORDS, call -> exchangeRecords(call.query().get("thread_id")));
        acapy.on("build", "GET", RECORDS, call -> exchangeRecords(call.query().get("thread_id")));
        acapy.on("build", "GET", "/status/config", Reply.ok(obj("config", obj(
                "debug.auto_respond_credential_offer", true,
                "debug.auto_store_credential", true
        )).toString()));

        // when
        var actual = target.ensure(issuer, CRED_DEF, holder, "c1", scope, new VirtualTime());

        // then
        then(actual.credentialId()).isEqualTo("r-build");
        then(actual.recordId()).isEqualTo("w-build");
        then(offers).hasSize(2);

        var anoncredsOffer = offers.getFirst();
        then(anoncredsOffer.path("connection_id").asText()).isEqualTo("c1");
        then(anoncredsOffer.path("filter").path("indy").path("cred_def_id").asText()).isEqualTo(CRED_DEF);
        then(attributes(anoncredsOffer)).containsExactly(
                "role=Builder",
                "holder_did=did:sov:DidBuild",
                "scope=%s".formatted(expectedScope),
                "issued_at=%s".formatted(attribute(anoncredsOffer, "issued_at"))
        );

        var credential = offers.get(1).path("filter").path("ld_proof").path("credential");
        then(credential.path("issuer").asText()).isEqualTo("did:sov:DidO");
        then(credential.path("credentialSubject").toString()).isEqualTo(expectedSubject);
        then(offers.get(1).path("filter").path("ld_proof").path("options").path("proofType").asText()).isEqualTo("Ed25519Signature2018");
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("the organization's, which names no repository", Optional.empty(), "",
                        "{\"id\":\"did:sov:DidBuild\",\"type\":\"Service\",\"role\":\"Builder\"}"),
                Arguments.of("the repository's, which names it", Optional.of(REPOSITORY), REPOSITORY, """
                        {"id":"did:sov:DidBuild","type":"Service","role":"Builder","scope":"https://github.com/chain-of-trust-lab/app-verified"}""")
        );
    }

    @DisplayName("T3. GIVEN a held credential that says something else, WHEN ensure, THEN fails naming the field")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test3(String name, Consumer<ObjectNode> breakAnoncreds, Consumer<ObjectNode> breakJsonLd, Fail expected) {
        // given
        var anoncredsJson = Data.read("%s/anoncreds.json".formatted(ROOT), ObjectNode.class);
        var jsonLdJson = Data.read("%s/json-ld.json".formatted(ROOT), ObjectNode.class);
        breakAnoncreds.accept(anoncredsJson);
        breakJsonLd.accept(jsonLdJson);
        anoncreds.add(anoncredsJson.toString());
        jsonLd.add(jsonLdJson.toString());

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.ensure(issuer, CRED_DEF, holder, "c1", Optional.empty(), new VirtualTime()));

        // then
        then(actual).hasMessage(expected.getMessage());
    }

    private static Stream<Arguments> test3() {
        Consumer<ObjectNode> keep = _ -> {};
        var anoncreds = "build holds an AnonCreds Builder credential";
        var jsonLd = "build holds a JSON-LD Builder credential";
        return Stream.of(
                Arguments.of("AnonCreds scope",
                        (Consumer<ObjectNode>) json -> ((ObjectNode) json.path("attrs")).put("scope", REPOSITORY),
                        keep,
                        Fail.ofUnexpectedValues(anoncreds, List.of("scope is %s, expected \"\"".formatted(REPOSITORY)))),
                Arguments.of("JSON-LD scope",
                        keep,
                        (Consumer<ObjectNode>) json -> subject(json).put("scope", REPOSITORY),
                        Fail.ofUnexpectedValues(jsonLd, List.of("credentialSubject.scope is %s, expected \"\"".formatted(REPOSITORY)))),
                Arguments.of("AnonCreds holder_did",
                        (Consumer<ObjectNode>) json -> ((ObjectNode) json.path("attrs")).put("holder_did", "did:sov:DidX"),
                        keep,
                        Fail.ofUnexpectedValues(anoncreds, List.of("holder_did is did:sov:DidX, expected did:sov:DidBuild"))),
                Arguments.of("JSON-LD actor type",
                        keep,
                        (Consumer<ObjectNode>) json -> subject(json).put("type", "Human"),
                        Fail.ofUnexpectedValues(jsonLd, List.of("credentialSubject.type is [Human], expected [Service]"))),
                Arguments.of("JSON-LD signed by another DID",
                        keep,
                        (Consumer<ObjectNode>) json -> ((ObjectNode) json.path("cred_value").path("proof"))
                                .put("verificationMethod", "did:sov:DidX#key-1"),
                        Fail.ofUnexpectedValues(jsonLd, List.of(
                                "proof.verificationMethod is did:sov:DidX#key-1, expected did:sov:DidO#..."))));
    }

    @DisplayName("T4. GIVEN the exchange ends but the holder has no credential, WHEN ensure, THEN fails")
    @Test
    void test4() {
        // given
        acapy.on("organization", "POST", SEND_OFFER, Reply.ok("{\"thread_id\": \"t1\"}"));
        acapy.on("organization", "GET", RECORDS, call -> exchangeRecords(call.query().get("thread_id")));
        acapy.on("build", "GET", RECORDS, call -> exchangeRecords(call.query().get("thread_id")));
        acapy.on("build", "GET", "/status/config", Reply.ok("{\"config\": {}}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.ensure(issuer, CRED_DEF, holder, "c1", Optional.empty(), new VirtualTime()));

        // then
        then(actual).hasMessage(Fail.ofNoCredentialAfterExchange("build", "indy", "Builder").getMessage());
    }

    @DisplayName("T5. GIVEN JSON-LD credentials in a wallet, WHEN findJsonLd, THEN the newest role credential about the holder from the issuer")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test5(String name, Consumer<ObjectNode> makeOther) {
        // given
        var mine = Data.read("%s/json-ld.json".formatted(ROOT), ObjectNode.class);
        var newer = mine.deepCopy().put("record_id", "w-newer");
        var other = mine.deepCopy().put("record_id", "w-other");
        makeOther.accept(other);
        jsonLd.addAll(List.of(mine.toString(), newer.toString(), other.toString()));

        // when
        var actual = target.findJsonLd(holder.agent(), holder, new Did("DidO"));

        // then
        then(actual).hasValueSatisfying(r -> then(r.recordId()).isEqualTo("w-newer"));
        then(acapy.call("build", "POST", "/credentials/w3c").body()).isEqualTo("{\"subject_ids\":[\"did:sov:DidBuild\"]}");
    }

    private static Stream<Arguments> test5() {
        return Stream.of(
                Arguments.of("a newest one from another issuer",
                        (Consumer<ObjectNode>) json -> ((ObjectNode) json.path("cred_value")).put("issuer", "did:sov:DidX")),
                Arguments.of("a newest one for another role",
                        (Consumer<ObjectNode>) json -> subject(json).put("role", "Tester")),
                Arguments.of("a newest one of another type",
                        (Consumer<ObjectNode>) json -> ((ObjectNode) json.path("cred_value")).putArray("type").add("VerifiableCredential"))
        );
    }

    private static String issued(boolean indy, Optional<String> scope) {
        if (indy) {
            var credential = Data.read("%s/anoncreds.json".formatted(ROOT), ObjectNode.class);
            ((ObjectNode) credential.path("attrs")).put("scope", scope.orElse(""));
            return credential.toString();
        }

        var credential = Data.read("%s/json-ld.json".formatted(ROOT), ObjectNode.class);
        scope.ifPresent(repository -> subject(credential).put("scope", repository));
        return credential.toString();
    }

    private static ObjectNode subject(ObjectNode jsonLd) {
        return (ObjectNode) jsonLd.path("cred_value").path("credentialSubject");
    }

    private static List<String> attributes(JsonNode offer) {
        return Json.list(offer.path("credential_preview").path("attributes"), JsonNode.class)
                .stream()
                .map(a -> "%s=%s".formatted(a.path("name").asText(), a.path("value").asText()))
                .toList();
    }

    private static String attribute(JsonNode offer, String name) {
        return attributes(offer)
                .stream()
                .filter(a -> a.startsWith("%s=".formatted(name)))
                .findFirst()
                .orElseThrow()
                .substring(name.length() + 1);
    }

    private static Reply exchangeRecords(String threadId) {
        if (threadId == null) return results(List.of());

        var record = obj("cred_ex_record", obj(
                "cred_ex_id", "x-%s".formatted(threadId),
                "thread_id", threadId,
                "state", "done",
                "created_at", threadId
        ));
        return results(List.of(record.toString()));
    }

    private static Reply results(List<String> items) {
        return Reply.ok("{\"results\": [%s]}".formatted(String.join(",", items)));
    }
}
