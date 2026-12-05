package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Roles;
import com.github.chainoftrustlab.bootstrap.steps.LedgerSetup;
import com.github.chainoftrustlab.bootstrap.steps.ProjectConnections;
import com.github.chainoftrustlab.bootstrap.steps.RoleIssuance;
import com.github.chainoftrustlab.bootstrap.steps.RoleRegistration;
import com.github.chainoftrustlab.bootstrap.steps.Startup;
import com.github.chainoftrustlab.bootstrap.support.Outputs;

/// The bootstrap: its steps in order. Each step is idempotent, so the whole is too: re-run it after every rebuild.
final class Bootstrap {
    private final Config config;

    Bootstrap(Config config) {
        this.config = config;
    }

    void run() {
        var agents = new Agents(config.agentsDomain(), config.adminKeys());
        var outputs = new Outputs(config.outputDir());
        agents.get(Roles.ISSUER); // fails before the long wait if the issuer is not configured

        new Startup(config.ledgerHost(), agents).run();
        var issuerDid = agents.publicDid(Roles.ISSUER);
        System.out.println("Issuer DID: " + issuerDid);

        var ledger = new LedgerSetup(config.ledgerHost(), agents.get(Roles.ISSUER), issuerDid, outputs).run();
        new RoleIssuance(agents, issuerDid, ledger.credDefId(), outputs).run();
        var connectionIds = new ProjectConnections(agents, outputs).run();
        new RoleRegistration(agents, issuerDid, ledger.issuerDidChanged(), config.agentsDomain()).run(connectionIds);
    }
}
