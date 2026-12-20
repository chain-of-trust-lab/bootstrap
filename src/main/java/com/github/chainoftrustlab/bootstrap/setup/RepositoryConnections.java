package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;

public enum RepositoryConnections {
    INSTANCE;

    public Progress.Connected run(Progress.Issued issued) {
        var context = issued.context();
        var actors = issued.actors();
        var repository = actors.custodian();

        var connections = new ArrayList<Connection>();
        var actorSideConnectionIds = new LinkedHashMap<Role, String>();
        var repositorySideConnectionIds = new LinkedHashMap<Role, String>();
        for (var role : Role.ACTORS) {
            var actor = actors.of(role);
            System.out.printf("%s (%s) to %s (%s)%n", actor.name(), actor.did(), repository.name(), repository.did());
            var connectionId = Connector.connect(actor, repository, context.time());
            actorSideConnectionIds.put(role, connectionId);
            repositorySideConnectionIds.put(role, Connector.accepted(repository, actor));
            connections.add(new Connection(actor.name(), actor.did(), connectionId));
        }

        context.repositoryConnections().write(repository.did(), connections);
        return new Progress.Connected(context, actors, issued.ledger(), actorSideConnectionIds, repositorySideConnectionIds);
    }
}
