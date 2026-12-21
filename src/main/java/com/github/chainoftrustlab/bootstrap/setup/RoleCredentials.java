package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.bootstrap.domain.RoleCredential;
import com.github.chainoftrustlab.bootstrap.support.Check;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static com.github.chainoftrustlab.acapy.support.Json.flat;
import static com.github.chainoftrustlab.acapy.support.Json.obj;
import static com.github.chainoftrustlab.acapy.support.Json.texts;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.NO_SCOPE;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.PROOF_TYPE;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_SCHEMA;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.VC_CONTEXT;

public enum RoleCredentials {
    INSTANCE;

    public RoleCredential ensure(
            Actor issuer,
            String credDefId,
            Actor holder,
            String connectionId,
            Optional<String> scope,
            Wait.Time time
    ) {
        var issuance = new Issuance(issuer, credDefId, holder, connectionId, scope, time);
        return new RoleCredential(issuance.anoncreds(), issuance.jsonLd());
    }

    public Optional<W3cRecord> findJsonLd(AgentAdmin wallet, Actor holder, Did issuerDid) {
        var titleAsJsonLd = holder.role().titleAsJsonLd();
        return wallet.credentials().w3c(List.of(holder.did().sov()))
                .stream()
                .filter(record -> texts(record.credValue().path("type")).contains("RoleCredential"))
                .filter(record -> record.issuerId().equals(issuerDid.sov()))
                .filter(record -> flat(record.subject()).stream().anyMatch(s -> s.path("role").asText().equals(titleAsJsonLd)))
                .reduce((first, second) -> second);
    }

    private record Issuance(
            Actor issuer,
            String credDefId,
            Actor holder,
            String connectionId,
            Optional<String> scope,
            Wait.Time time
    ) {
        AnonCredsCredential anoncreds() {
            var role = holder.role().title();
            var credential = findOrIssue("indy", role, this::findAnoncreds, this::anoncredsOffer);
            new Check()
                    .equal("role", credential.attr("role"), role)
                    .equal("holder_did", credential.attr("holder_did"), subject())
                    .equal("scope", credential.attr("scope"), anoncredsScope())
                    .present("issued_at", credential.attr("issued_at"))
                    .orFail("%s holds an AnonCreds %s credential".formatted(holder.name(), role));
            return credential;
        }

        W3cRecord jsonLd() {
            var role = holder.role();
            var title = role.titleAsJsonLd();
            var record = findOrIssue("ld_proof", title, () -> INSTANCE.findJsonLd(holder.agent(), holder, issuer.did()), this::jsonLdOffer);
            var vc = record.credValue();
            var credentialSubject = record.subject();
            new Check()
                    .equal("@context", texts(vc.path("@context")), List.of(VC_CONTEXT, ROLE_CONTEXT))
                    .equal("credentialSchema.id", vc.path("credentialSchema").path("id").asText(), ROLE_SCHEMA)
                    .equal("credentialSubject.id", credentialSubject.path("id").asText(), subject())
                    // credentialSubject.type may come back as a one-item list
                    .equal("credentialSubject.type", texts(credentialSubject.path("type")), List.of(role.actorType().term()))
                    .equal("credentialSubject.scope", credentialSubject.path("scope").asText(), scope.orElse(""))
                    .present("issuanceDate", vc.path("issuanceDate").asText())
                    .equal("proof.type", vc.path("proof").path("type").asText(), PROOF_TYPE)
                    .startsWith("proof.verificationMethod", vc.path("proof").path("verificationMethod").asText(),
                            "%s#".formatted(issuer.did().sov()))
                    .orFail("%s holds a JSON-LD %s credential".formatted(holder.name(), role.titleAsJsonLd()));
            return record;
        }

        private <T> T findOrIssue(String format, String role, Supplier<Optional<T>> find, Supplier<ObjectNode> offer) {
            var found = find.get();
            if (found.isPresent()) {
                System.out.printf("  %s credential exists%n", format);
                return found.get();
            }
            new CredentialExchange(issuer.agent(), holder.agent(), connectionId, format, time).run(offer.get());
            return find.get().orElseThrow(
                    () -> Fail.ofNoCredentialAfterExchange(holder.name(), format, role));
        }

        private Optional<AnonCredsCredential> findAnoncreds() {
            var wql = obj(
                    "cred_def_id", credDefId,
                    "attr::role::value", holder.role().title()
            );
            return holder.agent().credentials().get(wql).stream().findFirst();
        }

        private ObjectNode anoncredsOffer() {
            var offer = CredentialExchange.offer(connectionId, obj("indy", obj("cred_def_id", credDefId)));
            offer.set("credential_preview", obj(
                    "@type", "issue-credential/2.0/credential-preview",
                    "attributes", List.of(
                            obj("name", "role", "value", holder.role().title()),
                            obj("name", "holder_did", "value", subject()),
                            obj("name", "scope", "value", anoncredsScope()),
                            obj("name", "issued_at", "value", now()))));
            return offer;
        }

        private ObjectNode jsonLdOffer() {
            var role = holder.role();
            var credentialSubject = obj(
                    "id", subject(),
                    "type", role.actorType().term(),
                    "role", role.titleAsJsonLd()
            );
            scope.ifPresent(repository -> credentialSubject.put("scope", repository));
            return CredentialExchange.offer(connectionId, obj("ld_proof", obj(
                    "credential", obj(
                            "@context", List.of(VC_CONTEXT, ROLE_CONTEXT),
                            "type", List.of("VerifiableCredential", "RoleCredential"),
                            "issuer", issuer.did().sov(),
                            "issuanceDate", now(),
                            "credentialSchema", obj("id", ROLE_SCHEMA, "type", "JsonSchemaValidator2018"),
                            "credentialSubject", credentialSubject),
                    "options", obj("proofType", PROOF_TYPE))));
        }

        private String anoncredsScope() {
            return scope.orElse(NO_SCOPE);
        }

        private String subject() {
            return holder.did().sov();
        }

        private static String now() {
            return Instant.now()
                    .truncatedTo(ChronoUnit.SECONDS)
                    .toString();
        }
    }
}
