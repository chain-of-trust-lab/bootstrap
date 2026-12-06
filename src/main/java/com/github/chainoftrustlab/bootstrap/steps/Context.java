package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;

/// What the steps of one run share: the configuration, the agents' admin APIs and the output files.
public record Context(Config config, Agents agents, LedgerIdsFile ledgerIds, RoleCredentialsFile roleCredentials,
        ProjectConnectionsFile projectConnections) {
    /// fails at once if the issuer is not configured, before the long wait for the agents
    public static Context of(Config config) {
        var agents = new Agents(config.agentsDomain(), config.adminKeys());
        agents.get(Agents.ISSUER);
        var outputDir = config.outputDir();
        return new Context(config, agents, LedgerIdsFile.in(outputDir), RoleCredentialsFile.in(outputDir),
                ProjectConnectionsFile.in(outputDir));
    }

    public AgentAdmin issuer() {
        return agents.get(Agents.ISSUER);
    }

    public AgentAdmin project() {
        return agents.get(Agents.PROJECT);
    }
}
