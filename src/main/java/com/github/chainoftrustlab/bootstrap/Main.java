package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.setup.CheckEnvironment;
import com.github.chainoftrustlab.bootstrap.setup.ConnectActorsToRepository;
import com.github.chainoftrustlab.bootstrap.setup.Context;
import com.github.chainoftrustlab.bootstrap.setup.IssueOrganizationRoles;
import com.github.chainoftrustlab.bootstrap.setup.IssueRepositoryRoles;
import com.github.chainoftrustlab.bootstrap.setup.PrepareLedger;
import com.github.chainoftrustlab.bootstrap.setup.PrepareRepository;
import com.github.chainoftrustlab.bootstrap.setup.RecordResults;
import com.github.chainoftrustlab.bootstrap.setup.RegisterRoles;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Arrays;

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
        var environment = CheckEnvironment.INSTANCE.run(Context.of(config, time));
        var ledger = PrepareLedger.INSTANCE.run(environment);

        Arrays.stream(TargetApp.values())
                .map(app -> PrepareRepository.INSTANCE.run(ledger, app))
                .map(IssueOrganizationRoles.INSTANCE::run)
                .map(ConnectActorsToRepository.INSTANCE::run)
                .map(IssueRepositoryRoles.INSTANCE::run)
                .gather(RecordResults.INSTANCE.of(ledger))
                .forEach(RegisterRoles.INSTANCE::run);
    }
}
