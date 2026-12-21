package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Gatherer;

public enum RecordResults {
    INSTANCE;

    public Gatherer<Progress.RepositoryRolesIssued, ?, Progress.RepositoryRolesIssued> of(Progress.LedgerPrepared shared) {
        return Gatherer.ofSequential(
                () -> new ArrayList<Progress.RepositoryRolesIssued>(),
                (recorded, app, downstream) -> {
                    recorded.add(app);
                    write(shared, recorded);
                    return downstream.push(app);
                }
        );
    }

    private void write(Progress.LedgerPrepared shared, List<Progress.RepositoryRolesIssued> apps) {
        var context = shared.context();
        var ledger = shared.ledger();

        var repositories = apps.stream()
                .map(issued -> issued.connected().issued().app())
                .map(app -> new LedgerIdsFile.Repository(app.actors().targetApp(), app.actors().custodian().did(), app.repositoryCredDefId()))
                .toList();
        var fromOrganization = apps.stream()
                .map(issued -> issued.connected().issued().fromOrganization())
                .toList();
        var connections = apps.stream()
                .map(issued -> issued.connected().connections())
                .toList();
        var fromRepository = apps.stream()
                .map(Progress.RepositoryRolesIssued::fromRepository)
                .toList();

        context.ledgerIds().write(context.config().ledgerHost(), ledger.issuerDid(), ledger.schemaId(), ledger.credDefId(), repositories);
        context.roleCredentials().write(fromOrganization);
        context.repositoryConnections().write(connections);
        context.repositoryRoleCredentials().write(fromRepository);
    }
}
