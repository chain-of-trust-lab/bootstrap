package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.TargetApp;

public enum PrepareRepository {
    INSTANCE;

    public Progress.RepositoryPrepared run(Progress.LedgerPrepared shared, TargetApp targetApp) {
        var actors = TargetAppActors.resolve(shared.context(), targetApp);
        var repository = actors.custodian();
        System.out.printf("%s: repository DID %s%n", targetApp, repository.did());

        PrepareLedger.requireOnLedger(repository);
        var credDefId = PrepareLedger.ensureCredDef(repository.agent(), repository.did(), shared.ledger().schemaId());

        return new Progress.RepositoryPrepared(shared, actors, credDefId);
    }
}
