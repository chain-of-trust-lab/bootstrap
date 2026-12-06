package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import java.time.Duration;
import java.util.Map;

/// The ACA-Py admin API of one agent, at http://<name>.<domain>: one group per path prefix, one method per endpoint.
public final class AgentAdmin {
    private static final String API_KEY = "X-API-Key";

    private final RestClient rest;
    private final Server server;
    private final Wallet wallet;
    private final Ledger ledger;
    private final Schemas schemas;
    private final CredentialDefinitions credentialDefinitions;
    private final Connections connections;
    private final DidExchange didExchange;
    private final IssueCredential issueCredential;
    private final PresentProof presentProof;
    private final Credentials credentials;

    public AgentAdmin(String name, String domain, String apiKey) {
        this.rest = new RestClient(name, "%s.%s".formatted(name, domain), Map.of(API_KEY, apiKey), Duration.ofSeconds(30));
        this.server = new Server(rest);
        this.wallet = new Wallet(rest);
        this.ledger = new Ledger(rest);
        this.schemas = new Schemas(rest);
        this.credentialDefinitions = new CredentialDefinitions(rest);
        this.connections = new Connections(rest);
        this.didExchange = new DidExchange(rest);
        this.issueCredential = new IssueCredential(rest);
        this.presentProof = new PresentProof(rest);
        this.credentials = new Credentials(rest);
    }

    public String name() {
        return rest.name();
    }

    public String host() {
        return rest.host();
    }

    public Server server() {
        return server;
    }

    public Wallet wallet() {
        return wallet;
    }

    public Ledger ledger() {
        return ledger;
    }

    public Schemas schemas() {
        return schemas;
    }

    public CredentialDefinitions credentialDefinitions() {
        return credentialDefinitions;
    }

    public Connections connections() {
        return connections;
    }

    public DidExchange didExchange() {
        return didExchange;
    }

    public IssueCredential issueCredential() {
        return issueCredential;
    }

    public PresentProof presentProof() {
        return presentProof;
    }

    public Credentials credentials() {
        return credentials;
    }

    @Override
    public String toString() {
        return rest.toString();
    }
}
