package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;

public enum ProjectConnections {
    INSTANCE;

    public Progress.Connected run(Progress.Issued issued) {
        var context = issued.context();
        var project = context.project();
        var projectDid = context.publicDid(Context.PROJECT);

        var connections = new ArrayList<Connection>();
        var connectionIds = new LinkedHashMap<String, String>();
        for (var role : Role.ISSUANCE_ORDER) {
            if (role == Role.RELEASE_CUSTODIAN) continue;
            var name = role.agent();
            var agent = context.agent(name);
            var agentDid = context.publicDid(name);
            System.out.printf("%s (%s) to %s (%s)%n", name, agentDid, Context.PROJECT, projectDid);
            var connectionId = Connector.connect(agent, agentDid, project, projectDid, context.time());
            connectionIds.put(name, connectionId);
            connections.add(new Connection(name, agentDid, connectionId));
        }

        context.projectConnections().write(projectDid, connections);
        return new Progress.Connected(context, issued.ledger(), connectionIds);
    }
}
