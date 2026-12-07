package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

/// /present-proof-2.0
public final class PresentProof {
    private final RestClient rest;

    PresentProof(RestClient rest) {
        this.rest = rest;
    }

    /// GET /present-proof-2.0/records, filtered by the parameters that are not null
    public List<PresExRecord> records(String role, String connectionId, String state) {
        var query = Query.of(
                "role", role,
                "connection_id", connectionId,
                "state", state
        );
        var response = rest.get("/present-proof-2.0/records%s".formatted(query));
        return Json.list(response.path("results"), PresExRecord.class);
    }

    /// POST /present-proof-2.0/records/{id}/send-presentation
    public void sendPresentation(String presExId, JsonNode presentation) {
        rest.post("/present-proof-2.0/records/%s/send-presentation".formatted(presExId), presentation);
    }
}
