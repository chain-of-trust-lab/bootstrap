package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.CredExRecord;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public final class IssueCredential {
    private final RestClient rest;

    IssueCredential(RestClient rest) {
        this.rest = rest;
    }

    public String sendOffer(ObjectNode offer) {
        return rest.post("/issue-credential-2.0/send-offer", offer).path("thread_id").asText();
    }

    public List<CredExRecord> records(String connectionId, String role, String threadId) {
        var query = Query.of(
                "connection_id", connectionId,
                "role", role,
                "thread_id", threadId
        );
        var response = rest.get("/issue-credential-2.0/records%s".formatted(query));
        return Json.list(response.path("results"), CredExRecord.Result.class)
                .stream()
                .map(CredExRecord.Result::credExRecord)
                .toList();
    }

    public void sendRequest(String credExId) {
        rest.post("/issue-credential-2.0/records/%s/send-request".formatted(credExId), obj());
    }

    public void store(String credExId) {
        rest.post("/issue-credential-2.0/records/%s/store".formatted(credExId), obj());
    }
}
