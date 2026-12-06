package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Connector;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

/// Step 3: connects every agent that issues provenance credentials to the project agent, which holds the chain, so a
/// pipeline step can send its credential there. Writes project-connections.json.
///
/// Each issuing agent requests the connection itself, so the project agent sees the issuer's public DID.
public enum ProjectConnections {
    INSTANCE;

    /// the connection ids on the issuing side, by agent
    public SequencedMap<String, String> run(Context context) {
        var agents = context.agents();
        var project = context.project();
        var projectDid = agents.publicDid(Agents.PROJECT);

        var connections = new ArrayList<Connection>();
        var connectionIds = new LinkedHashMap<String, String>();
        for (var role : Role.values()) {
            if (role == Role.RELEASE_CUSTODIAN) continue;
            var name = role.agent();
            var agent = agents.get(name);
            var agentDid = agents.publicDid(name);
            System.out.printf("%s (%s) to %s (%s)%n", name, agentDid, Agents.PROJECT, projectDid);
            var connectionId = Connector.connect(agent, agentDid, project, projectDid);
            connectionIds.put(name, connectionId);
            connections.add(new Connection(name, agentDid, connectionId));
        }

        context.projectConnections().write(projectDid, connections);
        return connectionIds;
    }
}
