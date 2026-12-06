package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.http.Response;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;

/// Step 0: waits until the ledger and every agent answer, which takes a while after a rebuild.
public enum Startup {
    INSTANCE;

    public void run(Context context) {
        var ledgerHost = context.config().ledgerHost();
        System.out.printf("Waiting for ledger %s...%n", ledgerHost);
        Wait.STARTUP.require("ledger %s".formatted(ledgerHost), () -> ledgerReady(ledgerHost));
        for (var agent : context.agents().all()) {
            System.out.printf("Waiting for agent %s...%n", agent.host());
            Wait.STARTUP.require("agent %s".formatted(agent.name()), agent::ready);
        }
    }

    private static boolean ledgerReady(String ledgerHost) {
        var request = HttpRequest.newBuilder(URI.create("http://%s/status".formatted(ledgerHost)))
                .timeout(Duration.ofSeconds(10))
                .build();
        var response = Response.send(request);
        try {
            return response.ok() && response.json().path("ready").asBoolean(false);
        } catch (Fail _) {
            return false;
        }
    }
}
