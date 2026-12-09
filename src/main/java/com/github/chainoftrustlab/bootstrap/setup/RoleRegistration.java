package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.support.Fail;

public enum RoleRegistration {
    INSTANCE;

    public Progress.Registered run(Progress.Connected connected) {
        var context = connected.context();
        var actors = connected.actors();
        var ledger = connected.ledger();
        var custodian = actors.custodian();

        for (var entry : connected.connectionIds().entrySet()) {
            var holder = actors.of(entry.getKey());
            var presentation = new RolePresentation(context, holder, custodian, ledger.issuerDid(), entry.getValue());
            System.out.printf("%s: %s role on %s%n", holder.name(), holder.role().term(), custodian.name());

            if (presentation.registered()) {
                System.out.println("  role registered");
                continue;
            }

            if (ledger.issuerDidChanged()) throw Fail.ofIssuerDidChanged(custodian.name());

            var credential = RoleCredentials.INSTANCE.findJsonLd(holder.agent(), holder, ledger.issuerDid()).orElseThrow();
            presentation.run(credential);
            System.out.println("  role registered");
        }

        return new Progress.Registered(context, actors);
    }
}
