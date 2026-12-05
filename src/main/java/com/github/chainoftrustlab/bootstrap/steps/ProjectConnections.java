package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Connector;
import com.github.chainoftrustlab.bootstrap.domain.Roles;
import com.github.chainoftrustlab.bootstrap.support.Json;
import com.github.chainoftrustlab.bootstrap.support.Outputs;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// Step 3: connects every agent that issues provenance credentials to the project agent, which holds the chain, so a
/// pipeline step can send its credential there. Writes project-connections.json.
///
/// Each issuing agent requests the connection itself, so the project agent sees the issuer's public DID.
public final class ProjectConnections {
    private final Agents agents;
    private final Outputs outputs;

    public ProjectConnections(Agents agents, Outputs outputs) {
        this.agents = agents;
        this.outputs = outputs;
    }

    /// the connection ids on the issuing side, by agent
    public SequencedMap<String, String> run() {
        var project = agents.get(Roles.PROJECT);
        var projectDid = agents.publicDid(Roles.PROJECT);

        var connections = Json.MAPPER.createArrayNode();
        var connectionIds = new LinkedHashMap<String, String>();
        for (var name : Roles.BY_AGENT.sequencedKeySet()) {
            if (name.equals(Roles.PROJECT)) continue;
            var agent = agents.get(name);
            var agentDid = agents.publicDid(name);
            System.out.println(name + " (" + agentDid + ") to " + Roles.PROJECT + " (" + projectDid + ")");
            var connectionId = Connector.connect(agent, agentDid, project, projectDid);
            connectionIds.put(name, connectionId);
            connections.add(obj("agent", name, "did", agentDid.id(), "connection_id", connectionId));
        }

        outputs.write(Outputs.PROJECT_CONNECTIONS, obj(
                "project_did", projectDid.id(),
                "connections", connections));
        return connectionIds;
    }
}
