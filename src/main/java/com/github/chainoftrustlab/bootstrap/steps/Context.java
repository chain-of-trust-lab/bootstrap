package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.ledger.LedgerAdmin;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/// What the steps of one run share: the configuration, the admin APIs and the output files.
public record Context(
        Config config,
        LedgerAdmin ledger,
        SortedMap<String, AgentAdmin> agents,
        LedgerIdsFile ledgerIds,
        RoleCredentialsFile roleCredentials,
        ProjectConnectionsFile projectConnections
) {
    /// issues every role credential; it holds no role itself
    public static final String ISSUER = "organization";

    /// holds the run's provenance credentials; every other holder issues them
    public static final String PROJECT = Role.RELEASE_CUSTODIAN.agent();

    /// fails at once if the issuer is not configured, before the long wait for the agents
    public static Context of(Config config) {
        var agents = new TreeMap<String, AgentAdmin>();
        config.adminKeys().forEach((name, key) -> agents.put(name, new AgentAdmin(name, config.agentsDomain(), key)));
        var outputDir = config.outputDir();
        var context = new Context(
                config,
                new LedgerAdmin(config.ledgerHost()),
                Collections.unmodifiableSortedMap(agents),
                LedgerIdsFile.in(outputDir),
                RoleCredentialsFile.in(outputDir),
                ProjectConnectionsFile.in(outputDir)
        );
        context.issuer();
        return context;
    }

    public AgentAdmin agent(String name) {
        var agent = agents.get(name);
        if (agent == null) throw Fail.ofUnknownAgent(name);
        return agent;
    }

    public Did publicDid(String name) {
        var did = agent(name).wallet().didPublic();
        if (did.isEmpty()) throw Fail.ofNoPublicDid(name);
        return new Did(did);
    }

    public AgentAdmin issuer() {
        return agent(ISSUER);
    }

    public AgentAdmin project() {
        return agent(PROJECT);
    }
}
