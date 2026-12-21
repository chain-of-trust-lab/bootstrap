package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.api.ledger.LedgerAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;

public enum CheckEnvironment {
    INSTANCE;

    public Progress.EnvironmentChecked run(Context context) {
        var wait = Wait.startup(context.time());
        var ledger = context.ledger();
        System.out.printf("Waiting for ledger %s...%n", ledger.host());
        wait.require("ledger %s".formatted(ledger.host()), () -> ready(ledger));

        for (var agent : context.agents().values()) {
            System.out.printf("Waiting for agent %s...%n", agent.host());
            wait.require("agent %s".formatted(agent.name()), () -> ready(agent));
        }

        var organization = Role.ORGANIZATION_ISSUER;
        var issuer = Actor.resolve(context, organization.agent(), organization);

        return new Progress.EnvironmentChecked(context, issuer);
    }

    private static boolean ready(LedgerAdmin ledger) {
        var response = ledger.status();

        try {
            return response.ok() && response.json().path("ready").asBoolean(false);
        } catch (AcaPyFail _) {
            return false;
        }
    }

    private static boolean ready(AgentAdmin agent) {
        var status = agent.server().status().status();

        if (status == 401) throw Fail.ofApiKeyRejected(agent.name());

        return status == 200;
    }
}
