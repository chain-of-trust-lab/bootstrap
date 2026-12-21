package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.support.Fail;

public enum RegisterRoles {
    INSTANCE;

    public void run(Progress.RepositoryRolesIssued issued) {
        var connected = issued.connected();
        var app = connected.issued().app();
        var context = app.shared().context();
        var ledger = app.shared().ledger();
        var repository = app.actors().custodian();

        for (var entry : connected.actorSideConnectionIds().entrySet()) {
            var holder = app.actors().of(entry.getKey());
            var presentation = new RolePresentation(context, holder, repository, ledger.issuerDid(), entry.getValue());
            System.out.printf("%s: %s role on %s%n", holder.name(), holder.role().titleAsJsonLd(), repository.name());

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
    }
}
