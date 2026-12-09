package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.util.Set;

import static com.github.chainoftrustlab.bootstrap.support.Json.orEmpty;

public record Connection(
        String connectionId,
        String state,
        String theirDid,
        String createdAt
) implements Recorded {
    public Connection {
        connectionId = orEmpty(connectionId);
        state = orEmpty(state);
        theirDid = orEmpty(theirDid);
        createdAt = orEmpty(createdAt);
    }

    /// the requester sees "completed", the responder "active"
    public boolean active() {
        return state.equals("active") || state.equals("completed");
    }

    public boolean usable() {
        return !Set.of("abandoned", "error").contains(state);
    }

    public boolean isWith(Did did) {
        return did.matches(theirDid);
    }
}
