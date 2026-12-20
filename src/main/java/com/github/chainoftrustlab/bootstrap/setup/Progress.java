package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import java.util.SequencedMap;

public sealed interface Progress {
    Context context();

    Actors actors();

    record Started(Context context, Actors actors) implements Progress {}

    record OnLedger(Context context, Actors actors, LedgerSetup.Result ledger) implements Progress {}

    record Issued(Context context, Actors actors, LedgerSetup.Result ledger) implements Progress {}

    record Connected(
            Context context,
            Actors actors,
            LedgerSetup.Result ledger,
            SequencedMap<Role, String> actorSideConnectionIds,
            SequencedMap<Role, String> repositorySideConnectionIds
    ) implements Progress {}

    record RepositoryIssued(
            Context context,
            Actors actors,
            LedgerSetup.Result ledger,
            SequencedMap<Role, String> actorSideConnectionIds
    ) implements Progress {}

    record Registered(Context context, Actors actors) implements Progress {}
}
