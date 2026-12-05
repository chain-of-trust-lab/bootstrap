package com.github.chainoftrustlab.bootstrap.acapy;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.acapy.dto.CredExRecord;
import com.github.chainoftrustlab.bootstrap.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.Optional;
import java.util.Set;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// Drives one issue-credential v2 exchange from the issuer to a holder to the end, acting as the holder's controller
/// when the holder does not accept and store credentials on its own.
public final class CredentialExchange {
    private static final Set<String> UNFINISHED = Set.of("offer-sent", "request-received", "credential-issued");

    private final AgentAdmin issuer;
    private final AgentAdmin holder;
    private final String connectionId;
    /// indy or ld_proof
    private final String format;

    public CredentialExchange(AgentAdmin issuer, AgentAdmin holder, String connectionId, String format) {
        this.issuer = issuer;
        this.holder = holder;
        this.connectionId = connectionId;
        this.format = format;
    }

    /// an offer with this format filter that the issuer issues on its own
    public static ObjectNode offer(String connectionId, ObjectNode filter) {
        return obj(
                "connection_id", connectionId,
                "auto_issue", true,
                "auto_remove", false,
                "comment", "Role credential",
                "filter", filter);
    }

    /// resumes an unfinished exchange in this format, or sends the offer, then waits until both sides are done
    public void run(ObjectNode offer) {
        var inFlight = inFlightThread();
        String threadId;
        if (inFlight.isPresent()) {
            threadId = inFlight.get();
            System.out.println("  resuming " + format + " exchange " + threadId);
        } else {
            threadId = issuer.post("/issue-credential-2.0/send-offer", offer).path("thread_id").asText();
            System.out.println("  " + format + " offer sent");
        }
        var automatic = holderIsAutomatic();
        Wait.EXCHANGE.require(format + " credential exchange with " + holder.name(), () -> done(threadId, automatic));
        System.out.println("  " + format + " credential issued");
    }

    private Optional<String> inFlightThread() {
        var records = issuer.results("/issue-credential-2.0/records"
                + Query.of("connection_id", connectionId, "role", "issuer"), CredExRecord.Result.class);
        return Recorded.newest(records.stream().map(CredExRecord.Result::credExRecord)
                        .filter(r -> r.offers(format))
                        .filter(r -> UNFINISHED.contains(r.state())))
                .map(CredExRecord::threadId);
    }

    private static CredExRecord record(AgentAdmin agent, String threadId) {
        var records = agent.results("/issue-credential-2.0/records" + Query.of("thread_id", threadId),
                CredExRecord.Result.class);
        return records.isEmpty() ? CredExRecord.NONE : records.getFirst().credExRecord();
    }

    /// one step of the holder's controller: true once both sides are done
    private boolean done(String threadId, boolean holderIsAutomatic) {
        var holderRecord = record(holder, threadId);
        var holderState = holderRecord.state();
        var issuerState = record(issuer, threadId).state();
        if (holderState.equals("abandoned") || issuerState.equals("abandoned")) {
            throw new Fail("exchange with " + holder.name() + " was abandoned (holder: " + holderState + ", issuer: "
                    + issuerState + ")");
        }
        if (holderState.equals("done") && issuerState.equals("done")) return true;
        if (!holderIsAutomatic) {
            // this agent does not accept or store credentials on its own
            var path = "/issue-credential-2.0/records/" + holderRecord.credExId();
            switch (holderState) {
                case "offer-received" -> holder.post(path + "/send-request", obj());
                case "credential-received" -> holder.post(path + "/store", obj());
                default -> {
                }
            }
        }
        return false;
    }

    /// true if the holder accepts and stores credentials on its own
    private boolean holderIsAutomatic() {
        var config = holder.get("/status/config").path("config");
        return config.path("debug.auto_respond_credential_offer").asBoolean(false)
                && config.path("debug.auto_store_credential").asBoolean(false);
    }
}
