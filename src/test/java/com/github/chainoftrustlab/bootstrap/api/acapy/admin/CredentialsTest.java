package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. CredentialsTest.")
class CredentialsTest {
    private StubAcaPy acapy;
    private Credentials target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("build").credentials();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN a WQL query, WHEN get, THEN sends it as the wql parameter and reads the AnonCreds credentials")
    @Test
    void test1() {
        // given
        acapy.on("build", "GET", "/credentials", Reply.ok("{\"results\": [{\"referent\": \"r1\", \"attrs\": {\"role\": \"Builder\"}}]}"));
        var wql = obj("cred_def_id", "D1", "attr::role::value", "Builder");

        // when
        var actual = target.get(wql);

        // then
        then(actual.getFirst().referent()).isEqualTo("r1");
        then(actual.getFirst().attr("role")).isEqualTo("Builder");
        then(acapy.call("build", "GET", "/credentials").query()).isEqualTo(Map.of("wql", wql.toString()));
    }

    @DisplayName("T2. GIVEN subjects, WHEN w3c, THEN posts them and reads the W3C records")
    @Test
    void test2() {
        // given
        acapy.on("build", "POST", "/credentials/w3c", Reply.ok("{\"results\": [{\"record_id\": \"w1\", \"cred_value\": {}}]}"));

        // when
        var actual = target.w3c(List.of("did:sov:DidBuild"));

        // then
        then(actual.getFirst().recordId()).isEqualTo("w1");
        then(acapy.call("build", "POST", "/credentials/w3c").body()).isEqualTo("{\"subject_ids\":[\"did:sov:DidBuild\"]}");
    }
}
