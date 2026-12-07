package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/// Test fixtures under src/test/resources/data, e.g. data/api/acapy/dto/PresExRecordTest/role.json.
public final class Data {
    private Data() {}

    public static <T> T read(String path, Class<T> type) {
        var url = Data.class.getClassLoader().getResource("data/%s".formatted(path));
        if (url == null) throw new IllegalArgumentException("no fixture data/%s".formatted(path));

        try {
            return Json.MAPPER.readValue(url, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// a fixture as text, e.g. an expected output file
    public static String text(String path) {
        try (var in = Data.class.getClassLoader().getResourceAsStream("data/%s".formatted(path))) {
            if (in == null) throw new IllegalArgumentException("no fixture data/%s".formatted(path));
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// a JSON value written inline, e.g. in a text block
    public static <T> T parse(String json, Class<T> type) {
        try {
            return Json.MAPPER.readValue(json, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
