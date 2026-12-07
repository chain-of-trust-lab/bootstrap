package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.ledger.LedgerAdmin;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;

/// Waits until the ledger and every agent answer, which takes a while after a rebuild.
public enum Startup {
    INSTANCE;

    public Stage.Started run(Context context) {
        var ledger = context.ledger();
        System.out.printf("Waiting for ledger %s...%n", ledger.host());
        Wait.STARTUP.require("ledger %s".formatted(ledger.host()), () -> ready(ledger));

        for (var agent : context.agents().values()) {
            System.out.printf("Waiting for agent %s...%n", agent.host());
            Wait.STARTUP.require("agent %s".formatted(agent.name()), () -> ready(agent));
        }

        return new Stage.Started(context);
    }

    private static boolean ready(LedgerAdmin ledger) {
        var response = ledger.status();

        try {
            return response.ok() && response.json().path("ready").asBoolean(false);
        } catch (Fail _) {
            return false;
        }
    }

    /// a rejected API key will not get better by waiting, so it fails at once
    private static boolean ready(AgentAdmin agent) {
        var status = agent.server().status().status();

        if (status == 401) throw Fail.ofApiKeyRejected(agent.name());

        return status == 200;
    }
}
