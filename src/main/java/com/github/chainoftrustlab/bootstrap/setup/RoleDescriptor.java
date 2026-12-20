package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.acapy.support.Json;
import com.github.chainoftrustlab.bootstrap.domain.Vocabulary;
import java.util.List;

/// One input descriptor of repository-controller's role request, with the issuer it names.
record RoleDescriptor(String id, String issuer) {
    private static final String ISSUER_PATH = "$.issuer";

    /// empty unless every descriptor of the request asks for a RoleCredential
    static List<RoleDescriptor> of(PresExRecord record) {
        var descriptors = record
                .request()
                .path("presentation_definition")
                .path("input_descriptors");
        var roleDescriptors = Json
                .each(descriptors)
                .filter(RoleDescriptor::asksForRole)
                .map(RoleDescriptor::of)
                .toList();

        if (roleDescriptors.isEmpty() || roleDescriptors.size() != descriptors.size()) return List.of();

        return roleDescriptors;
    }

    private static boolean asksForRole(JsonNode descriptor) {
        return Json
                .each(descriptor.path("schema"))
                .anyMatch(s -> s.path("uri").asText().equals(Vocabulary.ROLE_TYPE));
    }

    private static RoleDescriptor of(JsonNode descriptor) {
        var issuer = Json
                .each(descriptor.path("constraints").path("fields"))
                .filter(field -> Json.texts(field.path("path")).contains(ISSUER_PATH))
                .map(field -> field.path("filter").path("const").asText())
                .findFirst()
                .orElse("");

        return new RoleDescriptor(descriptor.path("id").asText(), issuer);
    }
}
