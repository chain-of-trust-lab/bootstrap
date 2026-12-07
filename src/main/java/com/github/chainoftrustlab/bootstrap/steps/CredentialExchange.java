package com.github.chainoftrustlab.bootstrap.steps;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.CredExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.Optional;
import java.util.Set;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// One issue-credential v2 exchange, driven to the end. The bootstrap acts as the holder's controller when the holder
/// does not accept and store credentials on its own.
///
/// @param format indy or ld_proof
record CredentialExchange(AgentAdmin issuer, AgentAdmin holder, String connectionId, String format) {
    private static final Set<String> UNFINISHED = Set.of("offer-sent", "request-received", "credential-issued");

    /// an offer with this format filter that the issuer issues on its own
    static ObjectNode offer(String connectionId, ObjectNode filter) {
        return obj(
                "connection_id", connectionId,
                "auto_issue", true,
                "auto_remove", false,
                "comment", "Role credential",
                "filter", filter);
    }

    /// resumes an unfinished exchange or sends the offer, then waits until both sides are done
    void run(ObjectNode offer) {
        var inFlight = inFlightThread();

        String threadId;
        if (inFlight.isPresent()) {
            threadId = inFlight.get();
            System.out.printf("  resuming %s exchange %s%n", format, threadId);
        } else {
            threadId = issuer.issueCredential().sendOffer(offer);
            System.out.printf("  %s offer sent%n", format);
        }

        var automatic = holderIsAutomatic();
        var what = "%s credential exchange with %s".formatted(format, holder.name());
        Wait.EXCHANGE.require(what, () -> done(threadId, automatic));
        System.out.printf("  %s credential issued%n", format);
    }

    private Optional<String> inFlightThread() {
        var unfinished = issuer.issueCredential().records(connectionId, "issuer", null)
                .stream()
                .filter(r -> r.offers(format))
                .filter(r -> UNFINISHED.contains(r.state()));
        return Recorded.newest(unfinished).map(CredExRecord::threadId);
    }

    private static CredExRecord record(AgentAdmin agent, String threadId) {
        var records = agent.issueCredential().records(null, null, threadId);
        return records.isEmpty() ? CredExRecord.NONE : records.getFirst();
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
            switch (holderState) {
                case "offer-received" -> holder.issueCredential().sendRequest(holderRecord.credExId());
                case "credential-received" -> holder.issueCredential().store(holderRecord.credExId());
                default -> {}
            }
        }
        return false;
    }

    private boolean holderIsAutomatic() {
        var config = holder.server().statusConfig();
        return config.path("debug.auto_respond_credential_offer").asBoolean(false)
                && config.path("debug.auto_store_credential").asBoolean(false);
    }
}
