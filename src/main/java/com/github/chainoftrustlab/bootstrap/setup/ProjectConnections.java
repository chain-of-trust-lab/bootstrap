package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;

public enum ProjectConnections {
    INSTANCE;

    public Progress.Connected run(Progress.Issued issued) {
        var context = issued.context();
        var actors = issued.actors();
        var custodian = actors.custodian();

        var connections = new ArrayList<Connection>();
        var connectionIds = new LinkedHashMap<Role, String>();
        for (var role : Role.ISSUANCE_ORDER) {
            if (role == Role.RELEASE_CUSTODIAN) continue;
            var actor = actors.of(role);
            System.out.printf("%s (%s) to %s (%s)%n", actor.name(), actor.did(), custodian.name(), custodian.did());
            var connectionId = Connector.connect(actor, custodian, context.time());
            connectionIds.put(role, connectionId);
            connections.add(new Connection(actor.name(), actor.did(), connectionId));
        }

        context.projectConnections().write(custodian.did(), connections);
        return new Progress.Connected(context, actors, issued.ledger(), connectionIds);
    }
}
