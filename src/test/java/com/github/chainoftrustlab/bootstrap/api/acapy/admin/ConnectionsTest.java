package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.BDDAssertions.then;


@DisplayName("UT. ConnectionsTest.")
class ConnectionsTest {
    private static final String CONNECTIONS = """
            {"results": [{"connection_id": "c1", "state": "active", "their_did": "did:sov:X", "created_at": "1"}]}""";

    private StubAcaPy acapy;
    private Connections target;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("organization", "GET", "/connections", Reply.ok(CONNECTIONS));
        target = acapy.admin("organization").connections();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. WHEN get, THEN every connection, without a query")
    @Test
    void test1() {
        // when
        var actual = target.get();

        // then
        then(actual).containsExactly(new Connection("c1", "active", "did:sov:X", "1"));
        then(acapy.call("organization", "GET", "/connections").query()).isEmpty();
    }

    @DisplayName("T2. WHEN get a public DID, THEN filters by their_public_did")
    @Test
    void test2() {
        // when
        var actual = target.get("did:sov:X");

        // then
        then(actual).hasSize(1);
        then(acapy.call("organization", "GET", "/connections").query()).isEqualTo(Map.of("their_public_did", "did:sov:X"));
    }

    @DisplayName("T3. WHEN delete, THEN deletes the connection")
    @Test
    void test3() {
        // given
        acapy.on("organization", "DELETE", "/connections/c1", Reply.ok("{}"));

        // when
        target.delete("c1");

        // then
        acapy.call("organization", "DELETE", "/connections/c1");
    }
}
