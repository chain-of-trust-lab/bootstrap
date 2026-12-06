package com.github.chainoftrustlab.bootstrap.steps;

import java.util.SequencedMap;

/// What is known after each step. Each step takes one stage and returns the next, so the compiler keeps them in order.
public sealed interface Stage {
    Context context();

    /// the ledger and every agent answer
    record Started(Context context) implements Stage {}

    /// the RoleCredential schema and credential definition are on the ledger
    record OnLedger(Context context, LedgerSetup.Result ledger) implements Stage {}

    /// every agent holds its role credential
    record Issued(Context context, LedgerSetup.Result ledger) implements Stage {}

    /// @param connectionIds the connection to the project agent on each issuing agent's side, by agent
    record Connected(Context context, LedgerSetup.Result ledger, SequencedMap<String, String> connectionIds)
            implements Stage {}

    /// the project agent holds the role of every issuing agent
    record Registered(Context context) implements Stage {}
}
