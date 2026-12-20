package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.util.List;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;

record RolePresentation(Context context, Actor holder, Actor repository, Did issuerDid, String connectionId) {
    boolean registered() {
        var wallet = repository.agent();
        return RoleCredentials.INSTANCE.findJsonLd(wallet, holder, issuerDid).isPresent()
                && RoleCredentials.INSTANCE.findJsonLd(wallet, holder, repository.did()).isPresent();
    }

    void run(W3cRecord fromOrganization, W3cRecord fromRepository) {
        var wait = Wait.exchange(context.time());
        var what = "%s to register the role of %s".formatted(repository.name(), holder.name());
        var done = wait.until(what, () -> {
            if (registered()) return true;
            present(fromOrganization, fromRepository);
            return false;
        });

        if (!done) {
            throw Fail.ofRoleNotRegistered(repository.name(), holder.role().term(), holder.name(), wait.timeoutSeconds(),
                    lastOutcome(), context.config().agentsDomain());
        }
    }

    private void present(W3cRecord fromOrganization, W3cRecord fromRepository) {
        var roleRequests = requests("request-received")
                .stream()
                .filter(r -> !r.roleDescriptors().isEmpty());
        Recorded.newest(roleRequests).ifPresent(request -> sendPresentation(request, fromOrganization, fromRepository));
    }

    private void sendPresentation(PresExRecord request, W3cRecord fromOrganization, W3cRecord fromRepository) {
        var recordIds = obj();
        for (var descriptor : request.roleDescriptors()) {
            var credential = credentialFor(descriptor, fromOrganization, fromRepository);
            credential.ifPresent(c -> recordIds.putArray(descriptor.id()).add(c.recordId()));
        }

        var dif = obj(
                "issuer_id", holder.did().sov(),
                "record_ids", recordIds
        );
        var body = obj("dif", dif);

        holder.agent().presentProof().sendPresentation(request.presExId(), body);
        System.out.println("  roles presented");
    }

    private Optional<W3cRecord> credentialFor(PresExRecord.RoleDescriptor descriptor, W3cRecord fromOrganization, W3cRecord fromRepository) {
        if (issuerDid.matches(descriptor.issuer())) return Optional.of(fromOrganization);
        if (repository.did().matches(descriptor.issuer())) return Optional.of(fromRepository);

        return Optional.empty();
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
