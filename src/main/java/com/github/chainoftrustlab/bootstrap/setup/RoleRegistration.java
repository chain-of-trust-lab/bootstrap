package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.function.BooleanSupplier;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

public enum RoleRegistration {
    INSTANCE;

    public Progress.Registered run(Progress.Connected connected) {
        var context = connected.context();
        var actors = connected.actors();
        var ledger = connected.ledger();
        var issuerDid = ledger.issuerDid();
        var custodian = actors.custodian();
        var wait = Wait.exchange(context.time());

        for (var entry : connected.connectionIds().entrySet()) {
            var holder = actors.of(entry.getKey());
            var agent = holder.agent();
            var connectionId = entry.getValue();
            var role = holder.role();
            var subject = holder.did().sov();

            System.out.printf("%s: %s role on %s%n", holder.name(), role.term(), custodian.name());
            BooleanSupplier registered = () -> RoleCredentials.jsonLd(custodian.agent(), subject, role.term(), issuerDid).isPresent();

            if (registered.getAsBoolean()) {
                System.out.println("  role registered");
                continue;
            }

            if (ledger.issuerDidChanged()) {
                throw Fail.ofIssuerDidChanged(custodian.name());
            }

            var recordId = RoleCredentials.jsonLd(agent, subject, role.term(), issuerDid)
                    .orElseThrow()
                    .recordId();
            boolean done = wait.until("%s to register the role of %s".formatted(custodian.name(), holder.name()),
                    () -> {
                        if (registered.getAsBoolean()) return true;
                        presentRole(agent, connectionId, subject, recordId);
                        return false;
                    });

            if (!done) {
                throw Fail.ofRoleNotRegistered(custodian.name(), role.term(), holder.name(),
                        wait.timeoutSeconds(), lastPresentationOutcome(agent, connectionId),
                        context.config().agentsDomain());
            }
            System.out.println("  role registered");
        }
        return new Progress.Registered(context, actors);
    }

    private static void presentRole(AgentAdmin agent, String connectionId, String subject, String recordId) {
        var roleRequests = requests(agent, connectionId, "request-received").stream()
                .filter(r -> r.roleDescriptor().isPresent());
        Recorded.newest(roleRequests).ifPresent(request -> sendPresentation(agent, request, subject, recordId));
    }

    private static void sendPresentation(AgentAdmin agent, PresExRecord request, String subject, String recordId) {
        var descriptor = request.roleDescriptor().orElseThrow();

        var recordIds = obj(descriptor, List.of(recordId));
        var dif = obj(
                "issuer_id", subject,
                "record_ids", recordIds
        );
        var body = obj("dif", dif);

        agent.presentProof().sendPresentation(request.presExId(), body);
        System.out.println("  role presented");
    }

    private static String lastPresentationOutcome(AgentAdmin agent, String connectionId) {
        var records = requests(agent, connectionId, null);
        var rejections = records.stream().filter(r -> r.state().equals("abandoned"));
        return Recorded.newest(rejections)
                .map(r -> "rejected: %s".formatted(r.rejection()))
                .or(() -> Recorded.newest(records.stream()).map(r -> "last request %s".formatted(r.state())))
                .orElse("no request received");
    }

    private static List<PresExRecord> requests(AgentAdmin agent, String connectionId, String state) {
        return agent.presentProof().records("prover", connectionId, state);
    }
}
