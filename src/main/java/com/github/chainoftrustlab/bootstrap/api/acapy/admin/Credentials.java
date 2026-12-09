package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public final class Credentials {
    private final RestClient rest;

    Credentials(RestClient rest) {
        this.rest = rest;
    }

    public List<AnonCredsCredential> get(JsonNode wql) {
        var query = Query.of("wql", wql.toString());
        var response = rest.get("/credentials%s".formatted(query));
        return Json.list(response.path("results"), AnonCredsCredential.class);
    }

    public List<W3cRecord> w3c(List<String> subjectIds) {
        var response = rest.post("/credentials/w3c", obj("subject_ids", subjectIds));
        return Json.list(response.path("results"), W3cRecord.class);
    }
}
