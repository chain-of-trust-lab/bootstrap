package com.github.chainoftrustlab.bootstrap.support;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/// JSON helpers. ACA-Py answers in snake_case, so records with camelCase components read its responses as they are.
public final class Json {
    public static final ObjectMapper MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private Json() {}

    public static ObjectNode obj(Object... keyValues) {
        var node = MAPPER.createObjectNode();
        for (int i = 0; i < keyValues.length; i += 2) {
            node.set((String) keyValues[i], MAPPER.valueToTree(keyValues[i + 1]));
        }
        return node;
    }

    public static <T> List<T> list(JsonNode array, Class<T> type) {
        return each(array)
                .map(item -> MAPPER.convertValue(item, type))
                .toList();
    }

    public static Stream<JsonNode> each(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false);
    }

    /// a JSON-LD value can be one item or a list of items
    public static List<JsonNode> flat(JsonNode node) {
        if (node.isArray()) return each(node).toList();
        return hasValue(node) ? List.of(node) : List.of();
    }

    public static List<String> texts(JsonNode node) {
        return flat(node).stream()
                .map(JsonNode::asText)
                .toList();
    }

    public static boolean hasValue(JsonNode node) {
        return node != null && !node.isMissingNode() && !node.isNull();
    }

    public static String firstText(JsonNode node, String... pointers) {
        for (var pointer : pointers) {
            var value = node.at(pointer);
            if (hasValue(value) && !value.asText().isEmpty()) return value.asText();
        }
        return "";
    }

    public static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
