package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Response;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;

/// Step 0: waits until the ledger and every agent answer, which takes a while after a rebuild.
public final class Startup {
    private final String ledgerHost;
    private final Agents agents;

    public Startup(String ledgerHost, Agents agents) {
        this.ledgerHost = ledgerHost;
        this.agents = agents;
    }

    public void run() {
        System.out.println("Waiting for ledger " + ledgerHost + "...");
        Wait.STARTUP.require("ledger " + ledgerHost, this::ledgerReady);
        for (var agent : agents.all()) {
            System.out.println("Waiting for agent " + agent.host() + "...");
            Wait.STARTUP.require("agent " + agent.name(), agent::ready);
        }
    }

    private boolean ledgerReady() {
        var response = Response.send(HttpRequest.newBuilder(URI.create("http://" + ledgerHost + "/status"))
                .timeout(Duration.ofSeconds(10)).build());
        try {
            return response.ok() && response.json().path("ready").asBoolean(false);
        } catch (Fail e) {
            return false;
        }
    }
}
