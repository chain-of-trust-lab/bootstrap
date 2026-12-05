package com.github.chainoftrustlab.bootstrap.acapy.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

/// An issue-credential v2 exchange record (GET /issue-credential-2.0/records). The API wraps each one in
/// {"cred_ex_record": ...}, which {@link Result} reads.
public record CredExRecord(String credExId, String threadId, String state, String createdAt, JsonNode byFormat)
        implements Recorded {
    public static final CredExRecord NONE = new CredExRecord(null, null, null, null, null);

    public CredExRecord {
        credExId = orEmpty(credExId);
        threadId = orEmpty(threadId);
        state = orEmpty(state);
        createdAt = orEmpty(createdAt);
        byFormat = byFormat == null ? MissingNode.getInstance() : byFormat;
    }

    /// true if the offer is in this format (indy or ld_proof)
    public boolean offers(String format) {
        return byFormat.path("cred_offer").has(format);
    }

    public record Result(CredExRecord credExRecord) {
        public Result {
            credExRecord = credExRecord == null ? NONE : credExRecord;
        }
    }
}
