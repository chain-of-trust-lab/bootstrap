package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public record ProjectConnectionsFile(JsonFile file) {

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
