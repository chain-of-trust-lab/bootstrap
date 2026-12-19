package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

/// The prover side of present-proof v2 for one role: the holder answers repository-controller's role request with its
/// JSON-LD role credential until the project agent holds the role.
record RolePresentation(Context context, Actor holder, Actor custodian, Did issuerDid, String connectionId) {
    boolean registered() {
        return RoleCredentials.INSTANCE.findJsonLd(custodian.agent(), holder, issuerDid).isPresent();
    }

    void run(W3cRecord credential) {
        var wait = Wait.exchange(context.time());
        var what = "%s to register the role of %s".formatted(custodian.name(), holder.name());
        var done = wait.until(what, () -> {
            if (registered()) return true;
            present(credential.recordId());
            return false;
        });

        if (!done) {
            throw Fail.ofRoleNotRegistered(custodian.name(), holder.role().term(), holder.name(), wait.timeoutSeconds(),
                    lastOutcome(), context.config().agentsDomain());
        }
    }

    private void present(String recordId) {
        var roleRequests = requests("request-received")
                .stream()
                .filter(r -> r.roleDescriptor().isPresent());
        Recorded.newest(roleRequests).ifPresent(request -> sendPresentation(request, recordId));
    }

    private void sendPresentation(PresExRecord request, String recordId) {
        var descriptor = request.roleDescriptor().orElseThrow();

        var recordIds = obj(descriptor, List.of(recordId));
        var dif = obj(
                "issuer_id", holder.did().sov(),
                "record_ids", recordIds
        );
        var body = obj("dif", dif);

        holder.agent().presentProof().sendPresentation(request.presExId(), body);
        System.out.println("  role presented");
    }

    private String lastOutcome() {
        var records = requests(null);
        var rejections = records.stream().filter(r -> r.state().equals("abandoned"));
        return Recorded.newest(rejections)
                .map(r -> "rejected: %s".formatted(r.rejection()))
                .or(() -> Recorded.newest(records.stream()).map(r -> "last request %s".formatted(r.state())))
                .orElse("no request received");
    }

    private List<PresExRecord> requests(String state) {
        return holder.agent().presentProof().records("prover", connectionId, state);
    }
}
