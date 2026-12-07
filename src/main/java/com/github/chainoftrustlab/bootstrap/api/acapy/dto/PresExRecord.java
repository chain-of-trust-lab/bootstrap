package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.github.chainoftrustlab.bootstrap.domain.Vocabulary;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

/// A present-proof v2 exchange record (GET /present-proof-2.0/records).
public record PresExRecord(
        String presExId,
        String state,
        String errorMsg,
        String createdAt,
        JsonNode byFormat
)
        implements Recorded {
    public PresExRecord {
        presExId = orEmpty(presExId);
        state = orEmpty(state);
        createdAt = orEmpty(createdAt);
        byFormat = byFormat == null ? MissingNode.getInstance() : byFormat;
    }

    public String rejection() {
        return errorMsg == null ? "no reason given" : errorMsg;
    }

    /// the id of the input descriptor if the record requests exactly one RoleCredential. The bootstrap leaves other
    /// requests alone
    public Optional<String> roleDescriptor() {
        var descriptors = byFormat
                .path("pres_request")
                .path("dif")
                .path("presentation_definition")
                .path("input_descriptors");

        if (descriptors.size() != 1) return Optional.empty();

        var descriptor = descriptors.path(0);
        var asksForRole = Json
                .each(descriptor.path("schema"))
                .anyMatch(s -> s.path("uri").asText().equals(Vocabulary.ROLE_TYPE));

        return asksForRole ? Optional.ofNullable(descriptor.path("id").asText(null)) : Optional.empty();
    }
}
