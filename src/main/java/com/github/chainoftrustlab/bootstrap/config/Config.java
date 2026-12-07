package com.github.chainoftrustlab.bootstrap.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/// Where the ledger and the agents are, their admin API keys, and where to write the output files.
///
/// The keys come as a JSON object by agent name on stdin, never as arguments, so they never show up in a process list.
/// They are never printed, not even by {@link #toString()}.
public record Config(String ledgerHost, String agentsDomain, Path outputDir, SortedMap<String, String> adminKeys) {

    private static final List<String> OPTIONS = List.of("--ledger-host", "--agents-domain", "--output-dir");

    public static Config read(String[] args, InputStream stdin) {
        var options = new HashMap<String, String>();
        for (int i = 0; i < args.length; i += 2) {
            if (i + 1 >= args.length || !OPTIONS.contains(args[i])) throw Fail.ofUsage();
            options.put(args[i], args[i + 1]);
        }
        if (options.size() != OPTIONS.size()) throw Fail.ofUsage();

        SortedMap<String, String> keys;
        try {
            keys = Json.MAPPER.readValue(stdin, new TypeReference<TreeMap<String, String>>() {});
        } catch (IOException _) {
            throw Fail.ofMissingAdminKeys();
        }

        return new Config(
                options.get("--ledger-host"),
                options.get("--agents-domain"),
                Path.of(options.get("--output-dir")),
                keys
        );
    }

    @Override
    public String toString() {
        return "Config[ledgerHost=%s, agentsDomain=%s, outputDir=%s, adminKeys=%d agents]"
                .formatted(ledgerHost, agentsDomain, outputDir, adminKeys.size());
    }
}
