package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.testing.VirtualTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.assertj.core.api.BDDAssertions.then;

/// organization (DidO) connects to build (DidBuild)
@DisplayName("UT. ConnectorTest.")
class ConnectorTest {
    private static final Did FROM_DID = new Did("DidO");
    private static final Did TO_DID = new Did("DidBuild");

    @RegisterExtension
    private final VirtualTime time = new VirtualTime();

    private StubAcaPy acapy;
    private AgentAdmin from;
    private AgentAdmin to;

    /// the connections each side shows
    private final List<String> fromConnections = new ArrayList<>();
    private final List<String> toConnections = new ArrayList<>();

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        from = acapy.admin("organization");
        to = acapy.admin("build");
        acapy.on("organization", "GET", "/connections", _ -> connections(fromConnections));
        acapy.on("build", "GET", "/connections", _ -> connections(toConnections));
        acapy.on("organization", "POST", "/didexchange/create-request", _ -> {
            fromConnections.add(connection("c1", TO_DID));
            toConnections.add(connection("c1-build", FROM_DID));
            return Reply.ok("{}");
        });
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN no connection, WHEN connect, THEN requests one and returns its id once both sides show it")
    @Test
    void test1() {
        // when
        var actual = Connector.connect(from, FROM_DID, to, TO_DID);

        // then
        then(actual).isEqualTo("c1");
        then(acapy.call("organization", "POST", "/didexchange/create-request").query())
                .containsEntry("their_public_did", TO_DID.sov())
                .containsEntry("alias", "build");
    }

    @DisplayName("T2. GIVEN a connection both sides show, WHEN connect, THEN reuses it at once")
    @Test
    void test2() {
        // given
        fromConnections.add(connection("c0", TO_DID));
        toConnections.add(connection("c0-build", FROM_DID));

        // when
        var actual = Connector.connect(from, FROM_DID, to, TO_DID);

        // then
        then(actual).isEqualTo("c0");
        then(acapy.calls("organization", "POST", "/didexchange/create-request")).isEmpty();
        then(time.elapsed()).isZero();
    }

    @DisplayName("T3. GIVEN a connection the other side does not show, WHEN connect, THEN removes it after the stale wait and requests a new one")
    @Test
    void test3() {
        // given
        fromConnections.add(connection("c0", TO_DID));
        acapy.on("organization", "DELETE", "/connections/c0", _ -> {
            fromConnections.clear();
            return Reply.ok("{}");
        });

        // when
        var actual = Connector.connect(from, FROM_DID, to, TO_DID);

        // then
        then(actual).isEqualTo("c1");
        acapy.call("organization", "DELETE", "/connections/c0");
        then(time.elapsed()).isGreaterThan(Duration.ofSeconds(15));
    }

    @DisplayName("T4. GIVEN an agent that does not answer, WHEN sees, THEN false instead of failing")
    @Test
    void test4() {
        // given
        acapy.on("build", "GET", "/connections", new Reply(503, "{}"));

        // when
        var actual = Connector.sees(to, FROM_DID);

        // then
        then(actual).isFalse();
    }

    private static String connection(String id, Did theirDid) {
        return "{\"connection_id\": \"%s\", \"state\": \"active\", \"their_did\": \"%s\", \"created_at\": \"1\"}".formatted(id, theirDid.sov());
    }

    private static Reply connections(List<String> connections) {
        return Reply.ok("{\"results\": [%s]}".formatted(String.join(",", connections)));
    }
}
