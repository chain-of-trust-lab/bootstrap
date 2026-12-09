package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.ArrayList;

public enum RoleIssuance {
    INSTANCE;

    public Progress.Issued run(Progress.OnLedger onLedger) {
        var context = onLedger.context();
        var actors = onLedger.actors();
        var ledger = onLedger.ledger();
        var issuer = actors.issuer();
        var time = context.time();
        var holders = new ArrayList<RoleCredentialsFile.Holder>();

        for (var role : Role.ISSUANCE_ORDER) {
            var holder = actors.of(role);
            System.out.printf("%s (%s): %s, %s%n", holder.name(), holder.did(), role.anoncreds(), role.actorType().term());

            var connectionId = Connector.connect(issuer, holder, time);
            var credential = RoleCredentials.INSTANCE.ensure(issuer, ledger.credDefId(), holder, connectionId, time);
            holders.add(new RoleCredentialsFile.Holder(holder.name(), holder.did(), connectionId, credential));
        }

        context.roleCredentials().write(ledger.issuerDid(), ledger.credDefId(), holders);
        return new Progress.Issued(context, actors, ledger);
    }
}
