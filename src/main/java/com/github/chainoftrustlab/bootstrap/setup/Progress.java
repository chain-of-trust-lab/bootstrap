package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.util.SequencedMap;

public sealed interface Progress {
    record EnvironmentChecked(Context context, Actor issuer) implements Progress {}

    record LedgerPrepared(Context context, Actor issuer, PrepareLedger.Result ledger) implements Progress {}

    record RepositoryPrepared(LedgerPrepared shared, TargetAppActors actors, String repositoryCredDefId) implements Progress {}

    record OrganizationRolesIssued(RepositoryPrepared app, RoleCredentialsFile.Issued fromOrganization) implements Progress {}

    record ActorsConnected(
            OrganizationRolesIssued issued,
            RepositoryConnectionsFile.Repository connections,
            SequencedMap<Role, String> actorSideConnectionIds,
            SequencedMap<Role, String> repositorySideConnectionIds
    ) implements Progress {}

    record RepositoryRolesIssued(ActorsConnected connected, RoleCredentialsFile.Issued fromRepository) implements Progress {}
}
