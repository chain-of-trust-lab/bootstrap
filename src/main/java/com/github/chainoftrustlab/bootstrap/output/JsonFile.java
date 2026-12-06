package com.github.chainoftrustlab.bootstrap.output;

import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.core.util.Separators;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static com.fasterxml.jackson.core.util.DefaultIndenter.SYSTEM_LINEFEED_INSTANCE;
import static com.fasterxml.jackson.core.util.Separators.Spacing.AFTER;

/// A JSON file the bootstrap writes into the output directory.
record JsonFile(Path path) {
    // formats files the way jq does, so a re-run does not change ledger-ids.json (tracked in git) for nothing
    private static final ObjectWriter PRETTY = Json.MAPPER.writer(new DefaultPrettyPrinter()
            .withSeparators(Separators.createDefaultInstance().withObjectFieldValueSpacing(AFTER))
            .withArrayIndenter(SYSTEM_LINEFEED_INSTANCE));

    /// the file as the previous run wrote it, if it exists and is JSON
    Optional<JsonNode> read() {
        try {
            return Optional.of(Json.MAPPER.readTree(path.toFile()));
        } catch (IOException _) {
            return Optional.empty(); // missing (first run) or unreadable
        }
    }

    void write(JsonNode json) {
        try {
            Files.writeString(path, "%s\n".formatted(PRETTY.writeValueAsString(json)));
        } catch (IOException e) {
            throw Fail.ofWriteFailed(path, e.getMessage());
        }
        System.out.printf("Wrote %s%n", path);
    }
}
