package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.Optional;

/// Connects agents to each other's public DIDs (DID exchange), reusing a connection both sides still know.
final class Connector {
    private Connector() {}

    /// the connection id on the requesting side. A connection the other agent does not show within {@link Wait#STALE}
    /// is stale (the other agent was recreated) and is requested again
    static String connect(AgentAdmin from, Did fromDid, AgentAdmin to, Did toDid) {
        if (newest(from, toDid).isPresent()) {
            if (Wait.STALE.until("%s to show the existing connection".formatted(to.name()), () -> isActive(from, toDid) && sees(to, fromDid))) {
                System.out.println("  connection exists");
                return newest(from, toDid)
                        .orElseThrow()
                        .connectionId();
            }
            var stale = usable(from, toDid);
            for (var connection : stale) {
                from.connections().delete(connection.connectionId());
            }
            System.out.printf("  removed %d stale connection(s): %s does not know them (recreated?)%n", stale.size(), to.name());
        }
        from.didExchange().createRequest(toDid.sov(), to.name());

        System.out.println("  connection requested");
        Wait.EXCHANGE.require("connection from %s to %s".formatted(from.name(), to.name()), () -> isActive(from, toDid));
        Wait.EXCHANGE.require("%s to see %s on the connection".formatted(to.name(), fromDid), () -> sees(to, fromDid));

        return newest(from, toDid)
                .orElseThrow()
                .connectionId();
    }

    static List<Connection> usable(AgentAdmin agent, Did theirDid) {
        return agent.connections().get(theirDid.sov()).stream()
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

    /// the agent has an active connection to this public DID; false while it does not answer
    static boolean sees(AgentAdmin agent, Did did) {
        try {
            return agent.connections().get().stream()
                    .anyMatch(c -> c.isWith(did) && c.active());
        } catch (Fail _) {
            return false;
        }
    }
}
