package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.ArrayList;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.REPOSITORY;

public enum RoleIssuance {
    INSTANCE;

    public Progress.Issued run(Progress.OnLedger onLedger) {
        var context = onLedger.context();
        var actors = onLedger.actors();
        var ledger = onLedger.ledger();
        var holders = new ArrayList<RoleCredentialsFile.Holder>();

        holders.add(issue(onLedger, actors.custodian(), Optional.of(REPOSITORY)));
        for (var role : Role.ACTORS) {
            holders.add(issue(onLedger, actors.of(role), Optional.empty()));
        }

        context.roleCredentials().write(ledger.issuerDid(), ledger.credDefId(), holders);
        return new Progress.Issued(context, actors, ledger);
    }

    private static RoleCredentialsFile.Holder issue(Progress.OnLedger onLedger, Actor holder, Optional<String> scope) {
        var issuer = onLedger.actors().issuer();
        var time = onLedger.context().time();
        var role = holder.role();
        System.out.printf("%s (%s): %s, %s%n", holder.name(), holder.did(), role.anoncreds(), role.actorType().term());

        var connectionId = Connector.connect(issuer, holder, time);
        var credential = RoleCredentials.INSTANCE.ensure(issuer, onLedger.ledger().credDefId(), holder, connectionId, scope, time);
        return new RoleCredentialsFile.Holder(holder.name(), holder.did(), connectionId, credential);
    }
}
