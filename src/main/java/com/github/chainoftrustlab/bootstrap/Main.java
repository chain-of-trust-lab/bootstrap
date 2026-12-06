package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.steps.Context;
import com.github.chainoftrustlab.bootstrap.steps.LedgerSetup;
import com.github.chainoftrustlab.bootstrap.steps.ProjectConnections;
import com.github.chainoftrustlab.bootstrap.steps.RoleIssuance;
import com.github.chainoftrustlab.bootstrap.steps.RoleRegistration;
import com.github.chainoftrustlab.bootstrap.steps.Startup;
import com.github.chainoftrustlab.bootstrap.support.Fail;

/// The bootstrap: its steps in order. Each step is idempotent, so the whole is too: re-run it after every rebuild.
/// A failure ends the run with its message and exit code 1.
public final class Main {
    private Main() {}

    static void main(String[] args) {
        try {
            run(Config.read(args, System.in));
        } catch (Fail e) {
            System.err.printf("ERROR: %s%n", e.getMessage());
            System.exit(1);
        }
    }

    static void run(Config config) {
        var context = Context.of(config);
        Startup.INSTANCE.run(context);
        var ledger = LedgerSetup.INSTANCE.run(context);
        RoleIssuance.INSTANCE.run(context, ledger);
        var connectionIds = ProjectConnections.INSTANCE.run(context);
        RoleRegistration.INSTANCE.run(context, ledger, connectionIds);
    }
}
