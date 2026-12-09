package com.github.chainoftrustlab.bootstrap.setup;

import java.util.SequencedMap;

public sealed interface Progress {
    Context context();

    record Started(Context context) implements Progress {}

    record OnLedger(Context context, LedgerSetup.Result ledger) implements Progress {}

    record Issued(Context context, LedgerSetup.Result ledger) implements Progress {}

    record Connected(Context context, LedgerSetup.Result ledger, SequencedMap<String, String> connectionIds) implements Progress {}

    record Registered(Context context) implements Progress {}
}
