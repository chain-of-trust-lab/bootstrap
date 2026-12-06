package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// project-connections.json: the connection on which each issuing agent sends its provenance credentials to the
/// project agent.
public record ProjectConnectionsFile(JsonFile file) {

    /// the connection id is on the issuing agent's side
    public record Connection(String agent, Did did, String connectionId) {
        private ObjectNode apply() {
            return obj(
                    "agent", this.agent(),
                    "did", this.did().id(),
                    "connection_id", this.connectionId()
            );
        }
    }

    public static ProjectConnectionsFile in(Path directory) {
        return new ProjectConnectionsFile(new JsonFile(directory.resolve("project-connections.json")));
    }

    public void write(Did projectDid, List<Connection> connections) {
        file.write(obj(
                "project_did", projectDid.id(),
                "connections", connections.stream()
                        .map(Connection::apply)
                        .toList()));
    }
}
