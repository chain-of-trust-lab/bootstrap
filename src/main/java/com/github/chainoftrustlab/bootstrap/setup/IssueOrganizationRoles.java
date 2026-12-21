package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.ArrayList;
import java.util.Optional;

public enum IssueOrganizationRoles {
    INSTANCE;

    public Progress.OrganizationRolesIssued run(Progress.RepositoryPrepared app) {
        var shared = app.shared();
        var targetApp = app.actors().targetApp();
        System.out.printf("%s: role credentials from %s%n", targetApp, shared.issuer().name());

        var holders = new ArrayList<RoleCredentialsFile.Holder>();
        holders.add(issue(shared, app.actors().custodian(), Optional.of(targetApp.repository())));
        for (var actor : app.actors().byRole().values()) {
            holders.add(issue(shared, actor, Optional.empty()));
        }

        var ledger = shared.ledger();
        return new Progress.OrganizationRolesIssued(app, new RoleCredentialsFile.Issued(targetApp, ledger.issuerDid(), ledger.credDefId(), holders));
    }

    private static RoleCredentialsFile.Holder issue(Progress.LedgerPrepared shared, Actor holder, Optional<String> scope) {
        var issuer = shared.issuer();
        var time = shared.context().time();
        var role = holder.role();
        System.out.printf("%s (%s): %s, %s%n", holder.name(), holder.did(), role.title(), role.actorType().term());

        var connectionId = Connector.connect(issuer, holder, holder.name(), time);
        var credential = RoleCredentials.INSTANCE.ensure(issuer, shared.ledger().credDefId(), holder, connectionId, scope, time);
        return new RoleCredentialsFile.Holder(holder.name(), holder.did(), connectionId, credential);
    }
}
