package com.github.chainoftrustlab.bootstrap.acapy;

import com.github.chainoftrustlab.bootstrap.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Json;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.Optional;

/// Connects agents to each other's public DIDs (DID exchange), reusing a connection both sides still know.
public final class Connector {
    private Connector() {}

    /// Connects one agent to another agent's public DID, with its own public DID on the connection, and returns the
    /// connection id on the requesting side.
    ///
    /// An existing connection that the other agent does not show within {@link Wait#STALE} is stale: the other agent
    /// was recreated, and its new wallet does not know it. It is removed and requested again.
    public static String connect(AgentAdmin from, Did fromDid, AgentAdmin to, Did toDid) {
        if (newest(from, toDid).isPresent()) {
            if (Wait.STALE.until("%s to show the existing connection".formatted(to.name()),
                    () -> isActive(from, toDid) && sees(to, fromDid))) {
                System.out.println("  connection exists");
                return newest(from, toDid)
                        .orElseThrow()
                        .connectionId();
            }
            var stale = usable(from, toDid);
            for (var connection : stale) {
                from.delete("/connections/%s".formatted(connection.connectionId()));
            }
            System.out.printf("  removed %d stale connection(s): %s does not know them (recreated?)%n", stale.size(), to.name());
        }
        from.post("/didexchange/create-request%s".formatted(Query.of(
                "their_public_did", toDid.sov(), "use_public_did", "true", "alias", to.name())), null);
        System.out.println("  connection requested");
        Wait.EXCHANGE.require("connection from %s to %s".formatted(from.name(), to.name()),
                () -> isActive(from, toDid));
        Wait.EXCHANGE.require("%s to see %s on the connection".formatted(to.name(), fromDid),
                () -> sees(to, fromDid));
        return newest(from, toDid)
                .orElseThrow()
                .connectionId();
    }

    static List<Connection> usable(AgentAdmin agent, Did theirDid) {
        var query = Query.of("their_public_did", theirDid.sov());
        return agent.results("/connections%s".formatted(query), Connection.class).stream()
                .filter(Connection::usable)
                .toList();
    }

    static Optional<Connection> newest(AgentAdmin agent, Did theirDid) {
        return Recorded.newest(usable(agent, theirDid).stream());
    }

    static boolean isActive(AgentAdmin agent, Did theirDid) {
        return newest(agent, theirDid)
                .filter(Connection::active)
                .isPresent();
    }

    /// the agent has an active connection on which the other side shows this public DID
    static boolean sees(AgentAdmin agent, Did did) {
        var response = agent.tryGet("/connections");
        if (!response.ok()) return false;
        return Json.list(response.json().path("results"), Connection.class).stream()
                .anyMatch(c -> c.isWith(did) && c.active());
    }
}
