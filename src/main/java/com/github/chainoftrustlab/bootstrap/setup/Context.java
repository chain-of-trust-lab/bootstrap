package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.ledger.LedgerAdmin;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile;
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
        RepositoryConnectionsFile repositoryConnections,
        RoleCredentialsFile repositoryRoleCredentials,
        Wait.Time time
) {
    public static Context of(Config config, Wait.Time time) {
        var issuer = Role.ORGANIZATION_ISSUER.agent();
        if (!config.adminKeys().containsKey(issuer)) throw Fail.ofUnknownAgent(issuer);

        var agents = new TreeMap<String, AgentAdmin>();
        config.adminKeys().forEach((name, key) -> agents.put(name, new AgentAdmin(name, config.agentsDomain(), key)));
        var outputDir = config.outputDir();
        return new Context(
                config,
                new LedgerAdmin(config.ledgerHost()),
                Collections.unmodifiableSortedMap(agents),
                LedgerIdsFile.in(outputDir),
                RoleCredentialsFile.ofOrganizationIn(outputDir),
                RepositoryConnectionsFile.in(outputDir),
                RoleCredentialsFile.ofRepositoryIn(outputDir),
                time
        );
    }
}
