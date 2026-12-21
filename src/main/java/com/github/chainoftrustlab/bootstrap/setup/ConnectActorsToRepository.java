package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/// Connects each actor to its own target app's repository agent, never to another target app's.
public enum ConnectActorsToRepository {
    INSTANCE;

    /// The agents and the attestors find the repository agent's connection by this alias, whatever the target app.
    static final String REPOSITORY_ALIAS = "repository";

    public Progress.ActorsConnected run(Progress.OrganizationRolesIssued issued) {
        var time = issued.app().shared().context().time();
        var actors = issued.app().actors();
        var repository = actors.custodian();

        var connections = new ArrayList<Connection>();
        var actorSide = new LinkedHashMap<Role, String>();
        var repositorySide = new LinkedHashMap<Role, String>();
        for (var actor : actors.byRole().values()) {
            System.out.printf("%s (%s) to %s (%s)%n", actor.name(), actor.did(), repository.name(), repository.did());
            var connectionId = Connector.connect(actor, repository, REPOSITORY_ALIAS, time);
            actorSide.put(actor.role(), connectionId);
            repositorySide.put(actor.role(), Connector.accepted(repository, actor));
            connections.add(new Connection(actor.name(), actor.did(), connectionId));
        }

        var written = new RepositoryConnectionsFile.Repository(actors.targetApp(), repository.name(), repository.did(), connections);
        return new Progress.ActorsConnected(issued, written, actorSide, repositorySide);
    }
}
