package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.function.BooleanSupplier;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// Answers project-controller's role request (present-proof v2, DIF) for each issuing agent, as its controller would,
/// until the project agent holds the role.
public enum RoleRegistration {
    INSTANCE;

    public Stage.Registered run(Stage.Connected connected) {
        var context = connected.context();
        var ledger = connected.ledger();
        var issuerDid = ledger.issuerDid();
        var project = context.project();

        for (var entry : connected.connectionIds().entrySet()) {
            var agent = context.agent(entry.getKey());
            var connectionId = entry.getValue();
            var role = Role.of(agent.name());
            var subject = context.publicDid(agent.name()).sov();

            System.out.printf("%s: %s role on %s%n", agent.name(), role.term(), Context.PROJECT);
            BooleanSupplier registered = () -> RoleCredentials.jsonLd(project, subject, role.term(), issuerDid).isPresent();

            if (registered.getAsBoolean()) {
                System.out.println("  role registered");
                continue;
            }

            if (ledger.issuerDidChanged()) {
                throw Fail.ofIssuerDidChanged(Context.PROJECT);
            }

            // RoleIssuance checked that the agent holds it
            var recordId = RoleCredentials.jsonLd(agent, subject, role.term(), issuerDid)
                    .orElseThrow()
                    .recordId();
            boolean done = Wait.EXCHANGE.until("%s to register the role of %s".formatted(Context.PROJECT, agent.name()),
                    () -> {
                        if (registered.getAsBoolean()) return true;
                        presentRole(agent, connectionId, subject, recordId);
                        return false;
                    });

            if (!done) {
                throw Fail.ofRoleNotRegistered(Context.PROJECT, role.term(), agent.name(),
                        Wait.EXCHANGE.timeoutSeconds(), lastPresentationOutcome(agent, connectionId),
                        context.config().agentsDomain());
            }
            System.out.println("  role registered");
        }
        return new Stage.Registered(context);
    }

    /// answers the newest role request on this connection, if there is one
    private static void presentRole(AgentAdmin agent, String connectionId, String subject, String recordId) {
        var roleRequests = requests(agent, connectionId, "request-received").stream()
                .filter(r -> r.roleDescriptor().isPresent());
        Recorded.newest(roleRequests).ifPresent(request -> sendPresentation(agent, request, subject, recordId));
    }

    /// signed with the agent's own DID, presenting exactly its role credential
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

    /// why the role is not registered: the newest rejection says more than the newest request
    private static String lastPresentationOutcome(AgentAdmin agent, String connectionId) {
        var records = requests(agent, connectionId, null);
        var rejections = records.stream().filter(r -> r.state().equals("abandoned"));
        return Recorded.newest(rejections)
                .map(r -> "rejected: %s".formatted(r.rejection()))
                .or(() -> Recorded.newest(records.stream()).map(r -> "last request %s".formatted(r.state())))
                .orElse("no request received");
    }

    /// the agent's records as prover on this connection, in this state (null: any)
    private static List<PresExRecord> requests(AgentAdmin agent, String connectionId, String state) {
        return agent.presentProof().records("prover", connectionId, state);
    }
}
