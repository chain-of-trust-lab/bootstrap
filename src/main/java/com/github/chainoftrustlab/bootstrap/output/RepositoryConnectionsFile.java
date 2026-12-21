package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

import static com.github.chainoftrustlab.acapy.support.Json.obj;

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

    /// the connections of a target app's actors to its repository agent
    public record Repository(TargetApp targetApp, String agent, Did did, List<Connection> connections) {
        private ObjectNode apply() {
            return obj(
                    "repository", targetApp.repository(),
                    "repository_agent", agent,
                    "repository_did", did.id(),
                    "connections", connections.stream()
                            .map(Connection::apply)
                            .toList());
        }
    }

    public static RepositoryConnectionsFile in(Path directory) {
        return new RepositoryConnectionsFile(new JsonFile(directory.resolve("repository-connections.json")));
    }

    public void write(List<Repository> repositories) {
        var targetApps = new LinkedHashMap<String, ObjectNode>();
        repositories.forEach(repository -> targetApps.put(repository.targetApp().app(), repository.apply()));

        file.write(obj("target_apps", targetApps));
    }
}
