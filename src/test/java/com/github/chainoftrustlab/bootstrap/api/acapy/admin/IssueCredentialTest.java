package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. IssueCredentialTest.")
class IssueCredentialTest {
    private static final String RECORDS = "/issue-credential-2.0/records";

    private StubAcaPy acapy;
    private IssueCredential target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("organization").issueCredential();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN sendOffer, THEN posts the offer and returns the thread id")
    @Test
    void test1() {
        // given
        acapy.on("organization", "POST", "/issue-credential-2.0/send-offer", Reply.ok("{\"thread_id\": \"t1\"}"));
        var offer = obj("connection_id", "c1");

        // when
        var actual = target.sendOffer(offer);

        // then
        then(actual).isEqualTo("t1");
        then(acapy.call("organization", "POST", "/issue-credential-2.0/send-offer").body()).isEqualTo(offer.toString());
    }

    @DisplayName("T2. WHEN records, THEN filters by the parameters that are not null")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, String connectionId, String role, String threadId, Map<String, String> expected) {
        // given
        acapy.on("organization", "GET", RECORDS, Reply.ok("{\"results\": []}"));

        // when
        target.records(connectionId, role, threadId);

        // then
        then(acapy.call("organization", "GET", RECORDS).query()).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("by connection and role", "c1", "issuer", null, Map.of("connection_id", "c1", "role", "issuer")),
                Arguments.of("by thread", null, null, "t1", Map.of("thread_id", "t1")),
                Arguments.of("all", null, null, null, Map.of())
        );
    }

    @DisplayName("T3. GIVEN records wrapped in cred_ex_record, WHEN records, THEN returns them unwrapped")
    @Test
    void test3() {
        // given
        var reply = """
                {"results": [
                    {"cred_ex_record": {"cred_ex_id": "x1", "thread_id": "t1", "state": "done"}},
                    {"cred_ex_record": {"cred_ex_id": "x2", "thread_id": "t2", "state": "offer-sent"}}
                ]}""";
        acapy.on("organization", "GET", RECORDS, Reply.ok(reply));

        // when
        var actual = target.records(null, null, null);

        // then
        then(actual).extracting(r -> r.credExId()).containsExactly("x1", "x2");
        then(actual).extracting(r -> r.state()).containsExactly("done", "offer-sent");
    }

    @DisplayName("T4. WHEN sendRequest and store, THEN posts to the record's endpoints")
    @Test
    void test4() {
        // given
        acapy.on("organization", "POST", "%s/x1/send-request".formatted(RECORDS), Reply.ok("{}"));
        acapy.on("organization", "POST", "%s/x1/store".formatted(RECORDS), Reply.ok("{}"));

        // when
        target.sendRequest("x1");
        target.store("x1");

        // then
        then(acapy.call("organization", "POST", "%s/x1/send-request".formatted(RECORDS)).body()).isEqualTo("{}");
        then(acapy.call("organization", "POST", "%s/x1/store".formatted(RECORDS)).body()).isEqualTo("{}");
    }
}
