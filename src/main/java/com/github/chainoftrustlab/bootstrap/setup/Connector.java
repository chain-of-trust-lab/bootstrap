package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.acapy.dto.Connection;
import com.github.chainoftrustlab.acapy.dto.Recorded;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

final class Connector {
    private Connector() {}

    static String connect(Actor from, Actor to, String alias, Wait.Time time) {
        if (newest(from.agent(), to.did()).isPresent()) {
            BooleanSupplier bothShow = () -> isActive(from.agent(), to.did()) && sees(to.agent(), from.did());
            if (Wait.stale(time).until("%s to show the existing connection".formatted(to.name()), bothShow)) {
                System.out.println("  connection exists");
                return newest(from.agent(), to.did())
                        .orElseThrow()
                        .connectionId();
            }
            var stale = usable(from.agent(), to.did());
            for (var connection : stale) {
                from.agent().connections().delete(connection.connectionId());
            }
            System.out.printf("  removed %d stale connection(s): %s does not know them (recreated?)%n", stale.size(), to.name());
        }
        from.agent().didExchange().createRequest(to.did().sov(), alias);

        System.out.println("  connection requested");
        var exchange = Wait.exchange(time);
        exchange.require("connection from %s to %s".formatted(from.name(), to.name()), () -> isActive(from.agent(), to.did()));
        exchange.require("%s to see %s on the connection".formatted(to.name(), from.did()), () -> sees(to.agent(), from.did()));

        return newest(from.agent(), to.did())
                .orElseThrow()
                .connectionId();
    }

    /// The id of the connection that the requester made to this actor, as this actor knows it: this side records the
    /// requester in their_did only, so connections().get(theirPublicDid) does not find it.
    static String accepted(Actor actor, Actor requester) {
        var connections = actor.agent().connections().get()
                .stream()
                .filter(c -> c.isWith(requester.did()) && c.active());
        return Recorded.newest(connections)
                .orElseThrow(() -> Fail.ofNoAcceptedConnection(actor.name(), requester.name()))
                .connectionId();
    }

    static List<Connection> usable(AgentAdmin agent, Did theirDid) {
        return agent.connections().withTheirPublicDid(theirDid.sov()).stream()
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
        } catch (AcaPyFail _) {
            return false;
        }
    }
}
