package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.support.Fail;

public enum RoleRegistration {
    INSTANCE;

    public Progress.Registered run(Progress.RepositoryIssued issued) {
        var context = issued.context();
        var actors = issued.actors();
        var ledger = issued.ledger();
        var repository = actors.custodian();

        for (var entry : issued.actorSideConnectionIds().entrySet()) {
            var holder = actors.of(entry.getKey());
            var presentation = new RolePresentation(context, holder, repository, ledger.issuerDid(), entry.getValue());
            System.out.printf("%s: %s role on %s%n", holder.name(), holder.role().term(), repository.name());

            if (presentation.registered()) {
                System.out.println("  role registered");
                continue;
            }

            if (ledger.issuerDidChanged()) throw Fail.ofIssuerDidChanged(repository.name());

            var fromOrganization = RoleCredentials.INSTANCE.findJsonLd(holder.agent(), holder, ledger.issuerDid()).orElseThrow();
            var fromRepository = RoleCredentials.INSTANCE.findJsonLd(holder.agent(), holder, repository.did()).orElseThrow();
            presentation.run(fromOrganization, fromRepository);
            System.out.println("  role registered");
        }

        return new Progress.Registered(context, actors);
    }
}
