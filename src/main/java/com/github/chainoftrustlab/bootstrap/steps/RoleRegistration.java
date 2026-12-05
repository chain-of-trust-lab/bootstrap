package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Query;
import com.github.chainoftrustlab.bootstrap.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.domain.Roles;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.SequencedMap;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// Step 4: registers the roles of the issuing agents with the project agent's controller (project-controller).
///
/// project-controller asks every agent connected to the project agent with a public DID for its role credential
/// (present-proof v2, DIF), and stores it when the presentation is signed by that agent's own DID. This answers for
/// each issuing agent, as its controller would, and checks that the project agent then holds the role. Roles the
/// project agent already holds are skipped.
public final class RoleRegistration {
    private final Agents agents;
    private final AgentAdmin project;
    private final Did issuerDid;
    private final boolean issuerDidChanged;
    private final String agentsDomain;

    /// @param issuerDidChanged true if ledger-ids.json had no or another issuer_did before this run
    public RoleRegistration(Agents agents, Did issuerDid, boolean issuerDidChanged, String agentsDomain) {
        this.agents = agents;
        this.project = agents.get(Roles.PROJECT);
        this.issuerDid = issuerDid;
        this.issuerDidChanged = issuerDidChanged;
        this.agentsDomain = agentsDomain;
    }

    /// @param connectionIds the connection to the project agent on each issuing agent's side
    public void run(SequencedMap<String, String> connectionIds) {
        for (var entry : connectionIds.entrySet()) {
            var agent = agents.get(entry.getKey());
            var connectionId = entry.getValue();
            var role = Roles.BY_AGENT.get(agent.name());
            var subject = agents.publicDid(agent.name()).sov();
            System.out.println(agent.name() + ": " + role.term() + " role on " + Roles.PROJECT);
            if (projectHolds(subject, role)) {
                System.out.println("  role registered");
                continue;
            }
            if (issuerDidChanged) {
                throw new Fail("04.bootstrap/ledger-ids.json had no or another issuer_did before this run, so the "
                        + Roles.PROJECT + " agent's controller does not trust the organization yet.\nRun ./create.sh"
                        + " 03.agents, which replaces the " + Roles.PROJECT + " agent with the new issuer_did, then run"
                        + " the bootstrap again.");
            }
            // RoleIssuance checked that the agent holds it
            var recordId = RoleCredentials.jsonLd(agent, subject, role.term(), issuerDid).orElseThrow().recordId();
            if (!Wait.EXCHANGE.until(Roles.PROJECT + " to register the role of " + agent.name(),
                    () -> presentRole(agent, connectionId, subject, recordId, role))) {
                throw new Fail(Roles.PROJECT + " did not register the " + role.term() + " role of " + agent.name()
                        + " within " + Wait.EXCHANGE.timeoutSeconds() + "s ("
                        + lastPresentationOutcome(agent, connectionId) + ").\nCheck project-controller on the "
                        + Roles.PROJECT + " agent: ssh ec2-user@" + Roles.PROJECT + "." + agentsDomain
                        + " journalctl -u project-controller.\nIt trusts the issuer_did that 04.bootstrap/ledger-ids.json"
                        + " had when ./create.sh 03.agents last created the " + Roles.PROJECT + " agent.");
            }
            System.out.println("  role registered");
        }
    }

    private boolean projectHolds(String subject, Role role) {
        return RoleCredentials.jsonLd(project, subject, role.term(), issuerDid).isPresent();
    }

    /// one step of the agent's controller: true once the project agent holds the role. Otherwise it answers the
    /// newest role request from the project agent on this connection, if there is one
    private boolean presentRole(AgentAdmin agent, String connectionId, String subject, String recordId, Role role) {
        if (projectHolds(subject, role)) return true;
        Recorded.newest(requests(agent, connectionId, "request-received").stream()
                        .filter(r -> r.roleDescriptor().isPresent()))
                .ifPresent(request -> sendPresentation(agent, request, subject, recordId));
        return false;
    }

    /// signed with the agent's own DID, presenting exactly its role credential
    private static void sendPresentation(AgentAdmin agent, PresExRecord request, String subject, String recordId) {
        var descriptor = request.roleDescriptor().orElseThrow();
        agent.post("/present-proof-2.0/records/" + request.presExId() + "/send-presentation",
                obj("dif", obj("issuer_id", subject, "record_ids", obj(descriptor, List.of(recordId)))));
        System.out.println("  role presented");
    }

    /// why the project agent holds no role yet: the controller asks again after a rejection, so the newest rejection
    /// says more than the newest request
    private static String lastPresentationOutcome(AgentAdmin agent, String connectionId) {
        var records = requests(agent, connectionId, null);
        return Recorded.newest(records.stream().filter(r -> r.state().equals("abandoned")))
                .map(r -> "rejected: " + r.rejection())
                .or(() -> Recorded.newest(records.stream()).map(r -> "last request " + r.state()))
                .orElse("no request received");
    }

    /// the agent's present-proof v2 records on this connection in which it is the prover, in this state (null: any)
    private static List<PresExRecord> requests(AgentAdmin agent, String connectionId, String state) {
        var query = state == null
                ? Query.of("role", "prover", "connection_id", connectionId)
                : Query.of("role", "prover", "connection_id", connectionId, "state", state);
        return agent.results("/present-proof-2.0/records" + query, PresExRecord.class);
    }
}
