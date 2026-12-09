package com.github.chainoftrustlab.bootstrap.steps;

import java.util.SequencedMap;

public sealed interface Stage {
    Context context();

    record Started(Context context) implements Stage {}

    record OnLedger(Context context, LedgerSetup.Result ledger) implements Stage {}

    record Issued(Context context, LedgerSetup.Result ledger) implements Stage {}

    record Connected(Context context, LedgerSetup.Result ledger, SequencedMap<String, String> connectionIds) implements Stage {}

    record Registered(Context context) implements Stage {}
}
