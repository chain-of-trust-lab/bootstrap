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
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

public record Context(
        Config config,
        LedgerAdmin ledger,
        SortedMap<String, AgentAdmin> agents,
        LedgerIdsFile ledgerIds,
        RoleCredentialsFile roleCredentials,
        ProjectConnectionsFile projectConnections,
        Wait.Time time
) {
    public static final String ISSUER = "organization";

    public static final String PROJECT = Role.RELEASE_CUSTODIAN.agent();

    public static Context of(Config config, Wait.Time time) {
        var agents = new TreeMap<String, AgentAdmin>();
        config.adminKeys().forEach((name, key) -> agents.put(name, new AgentAdmin(name, config.agentsDomain(), key)));
        var outputDir = config.outputDir();
        var context = new Context(
                config,
                new LedgerAdmin(config.ledgerHost()),
                Collections.unmodifiableSortedMap(agents),
                LedgerIdsFile.in(outputDir),
                RoleCredentialsFile.in(outputDir),
                ProjectConnectionsFile.in(outputDir),
                time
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
