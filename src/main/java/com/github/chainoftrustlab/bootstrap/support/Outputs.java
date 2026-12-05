package com.github.chainoftrustlab.bootstrap.support;

import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.core.util.Separators;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static com.fasterxml.jackson.core.util.DefaultIndenter.SYSTEM_LINEFEED_INSTANCE;
import static com.fasterxml.jackson.core.util.Separators.Spacing.AFTER;

/// The JSON files the bootstrap writes into the output directory.
public final class Outputs {
    public static final String LEDGER_IDS = "ledger-ids.json";
    public static final String ROLE_CREDENTIALS = "role-credentials.json";
    public static final String PROJECT_CONNECTIONS = "project-connections.json";

    // formats files the way jq does, so a re-run does not change ledger-ids.json (tracked in git) for nothing
    private static final ObjectWriter PRETTY = Json.MAPPER.writer(new DefaultPrettyPrinter()
            .withSeparators(Separators.createDefaultInstance().withObjectFieldValueSpacing(AFTER))
            .withArrayIndenter(SYSTEM_LINEFEED_INSTANCE));

    private final Path directory;

    public Outputs(Path directory) {
        this.directory = directory;
    }

    /// the file as the previous run wrote it, if it exists and is JSON
    public Optional<JsonNode> read(String name) {
        try {
            return Optional.of(Json.MAPPER.readTree(directory.resolve(name).toFile()));
        } catch (IOException e) {
            return Optional.empty(); // missing (first run) or unreadable
        }
    }

    public void write(String name, JsonNode json) {
        var file = directory.resolve(name);
        try {
            Files.writeString(file, PRETTY.writeValueAsString(json) + "\n");
        } catch (IOException e) {
            throw new Fail("could not write " + file + ": " + e.getMessage());
        }
        System.out.println("Wrote " + file);
    }
}
