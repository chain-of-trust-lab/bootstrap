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
    static final String USAGE = """
            usage: java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
            with the admin API keys on stdin, as a JSON object by agent name: {"organization": "<key>", ...}""";
    private static final List<String> OPTIONS = List.of("--ledger-host", "--agents-domain", "--output-dir");

    public static Config read(String[] args, InputStream stdin) {
        var options = new HashMap<String, String>();
        for (int i = 0; i < args.length; i += 2) {
            if (i + 1 >= args.length || !OPTIONS.contains(args[i])) throw new Fail(USAGE);
            options.put(args[i], args[i + 1]);
        }
        if (options.size() != OPTIONS.size()) throw new Fail(USAGE);

        SortedMap<String, String> keys;
        try {
            keys = Json.MAPPER.readValue(stdin, new TypeReference<TreeMap<String, String>>() {
            });
        } catch (IOException e) {
            // the input holds the keys: never print it
            throw new Fail("expected the admin API keys on stdin, as a JSON object by agent name\n" + USAGE);
        }
        return new Config(options.get("--ledger-host"), options.get("--agents-domain"),
                Path.of(options.get("--output-dir")), keys);
    }

    @Override
    public String toString() {
        return "Config[ledgerHost=" + ledgerHost + ", agentsDomain=" + agentsDomain + ", outputDir=" + outputDir
                + ", adminKeys=" + adminKeys.size() + " agents]";
    }
}
