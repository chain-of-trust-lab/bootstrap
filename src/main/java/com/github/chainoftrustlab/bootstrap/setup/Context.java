package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.api.ledger.LedgerAdmin;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

public record Context(
        Config config,
        LedgerAdmin ledger,
        SequencedMap<String, AgentAdmin> agents,
        LedgerIdsFile ledgerIds,
        RoleCredentialsFile roleCredentials,
        RepositoryConnectionsFile repositoryConnections,
        RoleCredentialsFile repositoryRoleCredentials,
        Wait.Time time
) {
    /// the organization's agent and every agent of each target app, in that order; keys of other agents are ignored
    public static Context of(Config config, Wait.Time time) {
        var keys = config.adminKeys();
        var issuer = Role.ORGANIZATION_ISSUER.agent();
        if (!keys.containsKey(issuer)) throw Fail.ofUnknownAgent(issuer);

        var agents = new LinkedHashMap<String, AgentAdmin>();
        agents.put(issuer, new AgentAdmin(issuer, config.agentsDomain(), keys.get(issuer)));
        for (var targetApp : TargetApp.values()) {
            for (var role : TargetAppActors.ROLES) {
                var name = targetApp.agent(role);
                if (!keys.containsKey(name)) throw Fail.ofMissingAdminKey(name, targetApp);
                agents.put(name, new AgentAdmin(name, config.agentsDomain(), keys.get(name)));
            }
        }

        var outputDir = config.outputDir();
        return new Context(
                config,
                new LedgerAdmin(config.ledgerHost()),
                Collections.unmodifiableSequencedMap(agents),
                LedgerIdsFile.in(outputDir),
                RoleCredentialsFile.ofOrganizationIn(outputDir),
                RepositoryConnectionsFile.in(outputDir),
                RoleCredentialsFile.ofRepositoryIn(outputDir),
                time
        );
    }
}
