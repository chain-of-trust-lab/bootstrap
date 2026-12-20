package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.nio.file.Path;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public record RepositoryConnectionsFile(JsonFile file) {

    public record Connection(String agent, Did did, String connectionId) {
        private ObjectNode apply() {
            return obj(
                    "agent", this.agent(),
                    "did", this.did().id(),
                    "connection_id", this.connectionId()
            );
        }
    }

    public static RepositoryConnectionsFile in(Path directory) {
        return new RepositoryConnectionsFile(new JsonFile(directory.resolve("repository-connections.json")));
    }

    public void write(Did repositoryDid, List<Connection> connections) {
        file.write(obj(
                "repository_did", repositoryDid.id(),
                "connections", connections.stream()
                        .map(Connection::apply)
                        .toList()));
    }
}
