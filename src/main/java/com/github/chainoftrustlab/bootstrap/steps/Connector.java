package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.Optional;

final class Connector {
    private Connector() {}

    static String connect(AgentAdmin from, Did fromDid, AgentAdmin to, Did toDid, Wait.Time time) {
        if (newest(from, toDid).isPresent()) {
            if (Wait.stale(time).until("%s to show the existing connection".formatted(to.name()), () -> isActive(from, toDid) && sees(to, fromDid))) {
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
        var exchange = Wait.exchange(time);
        exchange.require("connection from %s to %s".formatted(from.name(), to.name()), () -> isActive(from, toDid));
        exchange.require("%s to see %s on the connection".formatted(to.name(), fromDid), () -> sees(to, fromDid));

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

    static boolean sees(AgentAdmin agent, Did did) {
        try {
            return agent.connections().get().stream()
                    .anyMatch(c -> c.isWith(did) && c.active());
        } catch (Fail _) {
            return false;
        }
    }
}
