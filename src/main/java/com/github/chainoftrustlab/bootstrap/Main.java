package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.setup.Context;
import com.github.chainoftrustlab.bootstrap.setup.LedgerSetup;
import com.github.chainoftrustlab.bootstrap.setup.Progress;
import com.github.chainoftrustlab.bootstrap.setup.RepositoryConnections;
import com.github.chainoftrustlab.bootstrap.setup.RepositoryIssuance;
import com.github.chainoftrustlab.bootstrap.setup.RoleIssuance;
import com.github.chainoftrustlab.bootstrap.setup.RoleRegistration;
import com.github.chainoftrustlab.bootstrap.setup.Startup;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.function.Function;

public final class Main {
    private Main() {}

    static void main(String[] args) {
        try {
            run(Config.read(args, System.in), Wait.Time.SYSTEM);
        } catch (Fail | AcaPyFail e) {
            System.err.printf("ERROR: %s%n", e.getMessage());
            System.exit(1);
        }
    }

    static void run(Config config, Wait.Time time) {
        Function<Context, Progress.Started> start = Startup.INSTANCE::run;
        start
                .andThen(LedgerSetup.INSTANCE::run)
                .andThen(RoleIssuance.INSTANCE::run)
                .andThen(RepositoryConnections.INSTANCE::run)
                .andThen(RepositoryIssuance.INSTANCE::run)
                .andThen(RoleRegistration.INSTANCE::run)
                .apply(Context.of(config, time));
    }
}
