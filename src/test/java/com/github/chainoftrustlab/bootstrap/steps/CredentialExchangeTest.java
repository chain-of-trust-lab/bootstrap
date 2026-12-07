package com.github.chainoftrustlab.bootstrap.steps;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.testing.VirtualTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. CredentialExchangeTest.")
@ExtendWith(VirtualTime.class)
class CredentialExchangeTest {
    private static final String RECORDS = "/issue-credential-2.0/records";
    private static final ObjectNode OFFER = CredentialExchange.offer("c1", obj("indy", obj("cred_def_id", "D1")));

    private StubAcaPy acapy;
    private CredentialExchange target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = new CredentialExchange(acapy.admin("organization"), acapy.admin("build"), "c1", "indy");
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN no unfinished exchange and a holder that stores on its own, WHEN run, THEN sends the offer and waits until done")
    @Test
    void test1() {
        // given
        holderIsAutomatic(true);
        acapy.on("organization", "POST", "/issue-credential-2.0/send-offer", Reply.ok("{\"thread_id\": \"t1\"}"));
        acapy.on("organization", "GET", RECORDS, call -> call.query().containsKey("thread_id")
                ? records(record("t1", "done", "indy"))
                : records());
        acapy.on("build", "GET", RECORDS, records(record("t1", "done", "indy")));

        // when
        target.run(OFFER);

        // then
        var sent = acapy.call("organization", "POST", "/issue-credential-2.0/send-offer");
        then(sent.body()).isEqualTo(OFFER.toString());
        then(acapy.calls("build", "POST", "%s/x-build/send-request".formatted(RECORDS))).isEmpty();
        then(acapy.calls("build", "POST", "%s/x-build/store".formatted(RECORDS))).isEmpty();
    }

    @DisplayName("T2. GIVEN an unfinished exchange in this format, WHEN run, THEN resumes it without sending an offer")
    @Test
    void test2() {
        // given
        holderIsAutomatic(true);
        acapy.on("organization", "GET", RECORDS, call -> call.query().containsKey("thread_id")
                ? records(record("t0", "done", "indy"))
                : records(record("t0", "offer-sent", "indy"), record("t9", "offer-sent", "ld_proof")));
        acapy.on("build", "GET", RECORDS, records(record("t0", "done", "indy")));

        // when
        target.run(OFFER);

        // then
        then(acapy.calls("organization", "POST", "/issue-credential-2.0/send-offer")).isEmpty();
        then(acapy.calls("build", "GET", RECORDS).getFirst().query()).isEqualTo(Map.of("thread_id", "t0"));
    }

    @DisplayName("T3. GIVEN an unfinished exchange in another format only, WHEN run, THEN sends a new offer")
    @Test
    void test3() {
        // given
        holderIsAutomatic(true);
        acapy.on("organization", "POST", "/issue-credential-2.0/send-offer", Reply.ok("{\"thread_id\": \"t1\"}"));
        acapy.on("organization", "GET", RECORDS, call -> call.query().containsKey("thread_id")
                ? records(record("t1", "done", "indy"))
                : records(record("t9", "offer-sent", "ld_proof")));
        acapy.on("build", "GET", RECORDS, records(record("t1", "done", "indy")));

        // when
        target.run(OFFER);

        // then
        acapy.call("organization", "POST", "/issue-credential-2.0/send-offer");
    }

    @DisplayName("T4. GIVEN a holder that does not accept or store on its own, WHEN run, THEN sends the request and stores the credential for it")
    @Test
    void test4() {
        // given
        holderIsAutomatic(false);
        var holderState = new AtomicReference<>("offer-received");
        acapy.on("organization", "POST", "/issue-credential-2.0/send-offer", Reply.ok("{\"thread_id\": \"t1\"}"));
        acapy.on("organization", "GET", RECORDS, call -> call.query().containsKey("thread_id")
                ? records(record("t1", holderState.get().equals("done") ? "done" : "offer-sent", "indy"))
                : records());
        acapy.on("build", "GET", RECORDS, _ -> records(record("t1", holderState.get(), "indy")));
        acapy.on("build", "POST", "%s/x-build/send-request".formatted(RECORDS), _ -> {
            holderState.set("credential-received");
            return Reply.ok("{}");
        });
        acapy.on("build", "POST", "%s/x-build/store".formatted(RECORDS), _ -> {
            holderState.set("done");
            return Reply.ok("{}");
        });

        // when
        target.run(OFFER);

        // then
        acapy.call("build", "POST", "%s/x-build/send-request".formatted(RECORDS));
        acapy.call("build", "POST", "%s/x-build/store".formatted(RECORDS));
    }

    @DisplayName("T5. GIVEN the holder abandoned the exchange, WHEN run, THEN fails with both states")
    @Test
    void test5() {
        // given
        holderIsAutomatic(true);
        acapy.on("organization", "POST", "/issue-credential-2.0/send-offer", Reply.ok("{\"thread_id\": \"t1\"}"));
        acapy.on("organization", "GET", RECORDS, call -> call.query().containsKey("thread_id")
                ? records(record("t1", "offer-sent", "indy"))
                : records());
        acapy.on("build", "GET", RECORDS, records(record("t1", "abandoned", "indy")));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(OFFER));

        // then
        then(actual).hasMessage(Fail.ofExchangeAbandoned("build", "abandoned", "offer-sent").getMessage());
    }

    private void holderIsAutomatic(boolean automatic) {
        var config = obj("config", obj(
                "debug.auto_respond_credential_offer", automatic,
                "debug.auto_store_credential", automatic
        ));
        acapy.on("build", "GET", "/status/config", Reply.ok(config.toString()));
    }

    /// a record of the exchange on this thread; the holder's cred_ex_id is x-build
    private static String record(String threadId, String state, String format) {
        return obj("cred_ex_record", obj(
                "cred_ex_id", "x-build",
                "thread_id", threadId,
                "state", state,
                "created_at", threadId,
                "by_format", obj("cred_offer", obj(format, obj()))
        )).toString();
    }

    private static Reply records(String... records) {
        return Reply.ok("{\"results\": [%s]}".formatted(String.join(",", records)));
    }
}
