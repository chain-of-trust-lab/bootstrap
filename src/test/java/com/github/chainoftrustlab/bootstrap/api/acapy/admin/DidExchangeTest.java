package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. DidExchangeTest.")
class DidExchangeTest {
    private StubAcaPy acapy;
    private DidExchange target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        target = acapy.admin("build").didExchange();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN createRequest, THEN requests the connection with the agent's own public DID")
    @Test
    void test1() {
        // given
        acapy.on("build", "POST", "/didexchange/create-request", Reply.ok("{}"));

        // when
        target.createRequest("did:sov:DidRepository", "repository agent");

        // then
        var expected = Map.of("their_public_did", "did:sov:DidRepository", "use_public_did", "true", "alias", "repository agent");
        then(acapy.call("build", "POST", "/didexchange/create-request").query()).isEqualTo(expected);
    }
}
