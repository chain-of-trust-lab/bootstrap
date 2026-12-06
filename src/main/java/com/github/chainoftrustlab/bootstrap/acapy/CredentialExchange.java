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
///
/// @param format indy or ld_proof
public record CredentialExchange(AgentAdmin issuer, AgentAdmin holder, String connectionId, String format) {
    private static final Set<String> UNFINISHED = Set.of("offer-sent", "request-received", "credential-issued");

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
            System.out.printf("  resuming %s exchange %s%n", format, threadId);
        } else {
            threadId = issuer.post("/issue-credential-2.0/send-offer", offer).path("thread_id").asText();
            System.out.printf("  %s offer sent%n", format);
        }
        var automatic = holderIsAutomatic();
        Wait.EXCHANGE.require("%s credential exchange with %s".formatted(format, holder.name()),
                () -> done(threadId, automatic));
        System.out.printf("  %s credential issued%n", format);
    }

    private Optional<String> inFlightThread() {
        var records = issuer.results("/issue-credential-2.0/records%s"
                .formatted(Query.of("connection_id", connectionId, "role", "issuer")), CredExRecord.Result.class);
        var unfinished = records.stream()
                .map(CredExRecord.Result::credExRecord)
                .filter(r -> r.offers(format))
                .filter(r -> UNFINISHED.contains(r.state()));
        return Recorded.newest(unfinished).map(CredExRecord::threadId);
    }

    private static CredExRecord record(AgentAdmin agent, String threadId) {
        var records = agent.results("/issue-credential-2.0/records%s".formatted(Query.of("thread_id", threadId)),
                CredExRecord.Result.class);
        return records.isEmpty() ? CredExRecord.NONE : records.getFirst().credExRecord();
    }

    /// one step of the holder's controller: true once both sides are done
    private boolean done(String threadId, boolean holderIsAutomatic) {
        var holderRecord = record(holder, threadId);
        var holderState = holderRecord.state();
        var issuerState = record(issuer, threadId).state();
        if (holderState.equals("abandoned") || issuerState.equals("abandoned")) {
            throw Fail.ofExchangeAbandoned(holder.name(), holderState, issuerState);
        }
        if (holderState.equals("done") && issuerState.equals("done")) return true;
        if (!holderIsAutomatic) {
            var path = "/issue-credential-2.0/records/%s".formatted(holderRecord.credExId());
            switch (holderState) {
                case "offer-received" -> holder.post("%s/send-request".formatted(path), obj());
                case "credential-received" -> holder.post("%s/store".formatted(path), obj());
                default -> {}
            }
        }
        return false;
    }

    private boolean holderIsAutomatic() {
        var config = holder.get("/status/config").path("config");
        return config.path("debug.auto_respond_credential_offer").asBoolean(false)
                && config.path("debug.auto_store_credential").asBoolean(false);
    }
}
