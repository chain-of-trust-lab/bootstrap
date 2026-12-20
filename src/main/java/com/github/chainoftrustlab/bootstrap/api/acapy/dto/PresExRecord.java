package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.github.chainoftrustlab.bootstrap.domain.Vocabulary;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

public record PresExRecord(
        String presExId,
        String state,
        String errorMsg,
        String createdAt,
        JsonNode byFormat
)
        implements Recorded {
    private static final String ISSUER_PATH = "$.issuer";

    public PresExRecord {
        presExId = orEmpty(presExId);
        state = orEmpty(state);
        createdAt = orEmpty(createdAt);
        byFormat = byFormat == null ? MissingNode.getInstance() : byFormat;
    }

    public String rejection() {
        return errorMsg == null ? "no reason given" : errorMsg;
    }

    public record RoleDescriptor(String id, String issuer) {}

    public List<RoleDescriptor> roleDescriptors() {
        var descriptors = byFormat
                .path("pres_request")
                .path("dif")
                .path("presentation_definition")
                .path("input_descriptors");
        var roleDescriptors = Json
                .each(descriptors)
                .filter(PresExRecord::asksForRole)
                .map(PresExRecord::roleDescriptor)
                .toList();

        if (roleDescriptors.isEmpty() || roleDescriptors.size() != descriptors.size()) return List.of();

        return roleDescriptors;
    }

    private static boolean asksForRole(JsonNode descriptor) {
        return Json
                .each(descriptor.path("schema"))
                .anyMatch(s -> s.path("uri").asText().equals(Vocabulary.ROLE_TYPE));
    }

    private static RoleDescriptor roleDescriptor(JsonNode descriptor) {
        var issuer = Json
                .each(descriptor.path("constraints").path("fields"))
                .filter(field -> Json.texts(field.path("path")).contains(ISSUER_PATH))
                .map(field -> field.path("filter").path("const").asText())
                .findFirst()
                .orElse("");

        return new RoleDescriptor(descriptor.path("id").asText(), issuer);
    }
}
