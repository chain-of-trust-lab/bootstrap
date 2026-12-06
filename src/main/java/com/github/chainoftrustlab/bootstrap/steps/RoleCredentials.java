package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Query;
import com.github.chainoftrustlab.bootstrap.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.util.List;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.flat;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// Finds role credentials in a wallet. Shared by the steps that issue roles and that register them.
final class RoleCredentials {
    private RoleCredentials() {}

    /// the holder's AnonCreds credential with this role under this credential definition
    static Optional<AnonCredsCredential> anoncreds(AgentAdmin holder, String credDefId, String role) {
        var wql = obj("cred_def_id", credDefId, "attr::role::value", role);
        return holder.results("/credentials%s".formatted(Query.of("wql", wql.toString())), AnonCredsCredential.class)
                .stream().findFirst();
    }

    /// the newest W3C credential record of this subject with this role, issued by this issuer
    static Optional<W3cRecord> jsonLd(AgentAdmin holder, String subject, String roleTerm, Did issuerDid) {
        var found = holder.post("/credentials/w3c", obj("subject_ids", List.of(subject)));
        return Json.list(found.path("results"), W3cRecord.class).stream()
                .filter(record -> texts(record.credValue().path("type")).contains("RoleCredential"))
                .filter(record -> record.issuerId().equals(issuerDid.sov()))
                .filter(record -> flat(record.subject()).stream()
                        .anyMatch(s -> s.path("role").asText().equals(roleTerm)))
                .reduce((first, second) -> second);
    }
}
