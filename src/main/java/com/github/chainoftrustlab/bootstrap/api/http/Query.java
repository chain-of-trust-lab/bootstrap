package com.github.chainoftrustlab.bootstrap.api.http;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;

/// Query strings for a {@link RestClient}.
public final class Query {
    private Query() {}

    /// "?key=value&..." from key-value pairs, with the values URL-encoded. A pair with a null value is left out, and
    /// no pairs give ""
    public static String of(String... keyValues) {
        var parameters = new StringJoiner("&", "?", "").setEmptyValue("");
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) parameters.add("%s=%s".formatted(keyValues[i], encode(keyValues[i + 1])));
        }
        return parameters.toString();
    }

    /// URL-encodes a value, with %20 for a space (URLEncoder gives +)
    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
