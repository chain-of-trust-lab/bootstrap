package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import java.util.List;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.flat;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

final class RoleCredentials {
    private RoleCredentials() {}

    static Optional<AnonCredsCredential> anoncreds(AgentAdmin holder, String credDefId, String role) {
        var wql = obj(
                "cred_def_id", credDefId,
                "attr::role::value", role
        );
        return holder.credentials().get(wql).stream().findFirst();
    }

    static Optional<W3cRecord> jsonLd(AgentAdmin holder, String subject, String roleTerm, Did issuerDid) {
        return holder.credentials().w3c(List.of(subject)).stream()
                .filter(record -> texts(record.credValue().path("type")).contains("RoleCredential"))
                .filter(record -> record.issuerId().equals(issuerDid.sov()))
                .filter(record -> flat(record.subject()).stream()
                        .anyMatch(s -> s.path("role").asText().equals(roleTerm)))
                .reduce((first, second) -> second);
    }
}
