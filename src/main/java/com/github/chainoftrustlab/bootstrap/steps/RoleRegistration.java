package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Query;
import com.github.chainoftrustlab.bootstrap.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.SequencedMap;
import java.util.function.BooleanSupplier;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// Step 4: registers the roles of the issuing agents with the project agent's controller (project-controller).
///
/// project-controller asks every agent connected to the project agent with a public DID for its role credential
/// (present-proof v2, DIF), and stores it when the presentation is signed by that agent's own DID. This answers for
/// each issuing agent, as its controller would, and checks that the project agent then holds the role. Roles the
/// project agent already holds are skipped.
public enum RoleRegistration {
    INSTANCE;

    /// @param connectionIds the connection to the project agent on each issuing agent's side
    public void run(Context context, LedgerSetup.Result ledger, SequencedMap<String, String> connectionIds) {
        var issuerDid = ledger.issuerDid();
        var project = context.project();
        for (var entry : connectionIds.entrySet()) {
            var agent = context.agents().get(entry.getKey());
            var connectionId = entry.getValue();
            var role = Role.of(agent.name());
            var subject = context.agents().publicDid(agent.name()).sov();
            System.out.printf("%s: %s role on %s%n", agent.name(), role.term(), Agents.PROJECT);
            BooleanSupplier registered = () -> RoleCredentials.jsonLd(project, subject, role.term(), issuerDid)
                    .isPresent();
            if (registered.getAsBoolean()) {
                System.out.println("  role registered");
                continue;
            }
            if (ledger.issuerDidChanged()) {
                throw Fail.ofIssuerDidChanged(Agents.PROJECT);
            }
            // RoleIssuance checked that the agent holds it
            var recordId = RoleCredentials.jsonLd(agent, subject, role.term(), issuerDid)
                    .orElseThrow()
                    .recordId();
            boolean done = Wait.EXCHANGE.until("%s to register the role of %s".formatted(Agents.PROJECT, agent.name()),
                    () -> {
                        if (registered.getAsBoolean()) return true;
                        presentRole(agent, connectionId, subject, recordId);
                        return false;
                    });
            if (!done) {
                throw Fail.ofRoleNotRegistered(Agents.PROJECT, role.term(), agent.name(),
                        Wait.EXCHANGE.timeoutSeconds(), lastPresentationOutcome(agent, connectionId),
                        context.config().agentsDomain());
            }
            System.out.println("  role registered");
        }
    }

    /// one step of the agent's controller: answers the newest role request from the project agent on this
    /// connection, if there is one
    private static void presentRole(AgentAdmin agent, String connectionId, String subject, String recordId) {
        var roleRequests = requests(agent, connectionId, "request-received").stream()
                .filter(r -> r.roleDescriptor().isPresent());
        Recorded.newest(roleRequests).ifPresent(request -> sendPresentation(agent, request, subject, recordId));
    }

    /// signed with the agent's own DID, presenting exactly its role credential
    private static void sendPresentation(AgentAdmin agent, PresExRecord request, String subject, String recordId) {
        var descriptor = request.roleDescriptor().orElseThrow();
        agent.post("/present-proof-2.0/records/%s/send-presentation".formatted(request.presExId()),
                obj("dif", obj("issuer_id", subject, "record_ids", obj(descriptor, List.of(recordId)))));
        System.out.println("  role presented");
    }

    /// why the project agent holds no role yet: the controller asks again after a rejection, so the newest rejection
    /// says more than the newest request
    private static String lastPresentationOutcome(AgentAdmin agent, String connectionId) {
        var records = requests(agent, connectionId, null);
        var rejections = records.stream().filter(r -> r.state().equals("abandoned"));
        return Recorded.newest(rejections)
                .map(r -> "rejected: %s".formatted(r.rejection()))
                .or(() -> Recorded.newest(records.stream()).map(r -> "last request %s".formatted(r.state())))
                .orElse("no request received");
    }

    /// the agent's present-proof v2 records on this connection in which it is the prover, in this state (null: any)
    private static List<PresExRecord> requests(AgentAdmin agent, String connectionId, String state) {
        var query = state == null
                ? Query.of("role", "prover", "connection_id", connectionId)
                : Query.of("role", "prover", "connection_id", connectionId, "state", state);
        return agent.results("/present-proof-2.0/records%s".formatted(query), PresExRecord.class);
    }
}
