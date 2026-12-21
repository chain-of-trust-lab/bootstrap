package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.ArrayList;
import java.util.Optional;

public enum IssueRepositoryRoles {
    INSTANCE;

    public Progress.RepositoryRolesIssued run(Progress.ActorsConnected connected) {
        var app = connected.issued().app();
        var targetApp = app.actors().targetApp();
        var repository = app.actors().custodian();
        var credDefId = app.repositoryCredDefId();
        var scope = targetApp.repository();
        var time = app.shared().context().time();

        var holders = new ArrayList<RoleCredentialsFile.Holder>();
        for (var entry : connected.repositorySideConnectionIds().entrySet()) {
            var holder = app.actors().of(entry.getKey());
            var connectionId = entry.getValue();
            System.out.printf("%s (%s): %s for %s, from %s%n", holder.name(), holder.did(), holder.role().title(), scope,
                    repository.name());

            var credential = RoleCredentials.INSTANCE.ensure(repository, credDefId, holder, connectionId, Optional.of(scope), time);
            holders.add(new RoleCredentialsFile.Holder(holder.name(), holder.did(), connectionId, credential));
        }

        var issued = new RoleCredentialsFile.Issued(targetApp, repository.did(), credDefId, holders);
        return new Progress.RepositoryRolesIssued(connected, issued);
    }
}
