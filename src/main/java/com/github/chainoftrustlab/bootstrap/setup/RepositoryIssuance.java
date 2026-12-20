package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.ArrayList;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.REPOSITORY;

public enum RepositoryIssuance {
    INSTANCE;

    public Progress.RepositoryIssued run(Progress.Connected connected) {
        var context = connected.context();
        var actors = connected.actors();
        var ledger = connected.ledger();
        var repository = actors.custodian();
        var holders = new ArrayList<RoleCredentialsFile.Holder>();

        for (var entry : connected.repositorySideConnectionIds().entrySet()) {
            var holder = actors.of(entry.getKey());
            var connectionId = entry.getValue();
            System.out.printf("%s (%s): %s for %s, from %s%n", holder.name(), holder.did(), holder.role().anoncreds(), REPOSITORY,
                    repository.name());

            var credential = RoleCredentials.INSTANCE.ensure(repository, ledger.repositoryCredDefId(), holder, connectionId,
                    Optional.of(REPOSITORY), context.time());
            holders.add(new RoleCredentialsFile.Holder(holder.name(), holder.did(), connectionId, credential));
        }

        context.repositoryRoleCredentials().write(repository.did(), ledger.repositoryCredDefId(), holders);
        return new Progress.RepositoryIssued(context, actors, ledger, connected.actorSideConnectionIds());
    }
}
