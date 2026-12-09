package com.github.chainoftrustlab.bootstrap.setup;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.RoleCredential;
import com.github.chainoftrustlab.bootstrap.support.Check;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Wait;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.PROOF_TYPE;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.REPOSITORY;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.ROLE_SCHEMA;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.SCOPE;
import static com.github.chainoftrustlab.bootstrap.domain.Vocabulary.VC_CONTEXT;
import static com.github.chainoftrustlab.bootstrap.support.Json.flat;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// The role credential the Organization Issuer gives each actor, as AnonCreds and as W3C JSON-LD: what it contains,
/// how it is found in a wallet, and how it is issued when it is missing.
public enum RoleCredentials {
    INSTANCE;

    /// Finds the holder's role credential in both formats, issues what is missing over the connection, and checks that
    /// both say what the Organization Issuer states.
    public RoleCredential ensure(Actor issuer, String credDefId, Actor holder, String connectionId, Wait.Time time) {
        var issuance = new Issuance(issuer, credDefId, holder, connectionId, time);
        return new RoleCredential(issuance.anoncreds(), issuance.jsonLd());
    }

    /// The newest JSON-LD role credential about the holder, issued by the issuer DID, in the given wallet: the holder's own
    /// or the project agent's.
    public Optional<W3cRecord> findJsonLd(AgentAdmin wallet, Actor holder, Did issuerDid) {
        var term = holder.role().term();
        return wallet.credentials().w3c(List.of(holder.did().sov()))
                .stream()
                .filter(record -> texts(record.credValue().path("type")).contains("RoleCredential"))
                .filter(record -> record.issuerId().equals(issuerDid.sov()))
                .filter(record -> flat(record.subject()).stream().anyMatch(s -> s.path("role").asText().equals(term)))
                .reduce((first, second) -> second);
    }

    private record Issuance(Actor issuer, String credDefId, Actor holder, String connectionId, Wait.Time time) {
        AnonCredsCredential anoncreds() {
            var role = holder.role().anoncreds();
            var credential = findOrIssue("indy", role, this::findAnoncreds, this::anoncredsOffer);
            new Check()
                    .equal("role", credential.attr("role"), role)
                    .equal("holder_did", credential.attr("holder_did"), subject())
                    .equal("scope", credential.attr("scope"), SCOPE)
                    .present("issued_at", credential.attr("issued_at"))
                    .orFail("%s holds an AnonCreds %s credential".formatted(holder.name(), role));
            return credential;
        }

        W3cRecord jsonLd() {
            var role = holder.role();
            var record = findOrIssue("ld_proof", role.term(), () -> INSTANCE.findJsonLd(holder.agent(), holder, issuer.did()), this::jsonLdOffer);
            var vc = record.credValue();
            var credentialSubject = record.subject();
            new Check()
                    .equal("@context", texts(vc.path("@context")), List.of(VC_CONTEXT, ROLE_CONTEXT))
                    .equal("credentialSchema.id", vc.path("credentialSchema").path("id").asText(), ROLE_SCHEMA)
                    .equal("credentialSubject.id", credentialSubject.path("id").asText(), subject())
                    // credentialSubject.type may come back as a one-item list
                    .equal("credentialSubject.type", texts(credentialSubject.path("type")), List.of(role.actorType().term()))
                    .equal("credentialSubject.scope", credentialSubject.path("scope").asText(), REPOSITORY)
                    .present("issuanceDate", vc.path("issuanceDate").asText())
                    .equal("proof.type", vc.path("proof").path("type").asText(), PROOF_TYPE)
                    .startsWith("proof.verificationMethod", vc.path("proof").path("verificationMethod").asText(),
                            "%s#".formatted(issuer.did().sov()))
                    .orFail("%s holds a JSON-LD %s credential".formatted(holder.name(), role.term()));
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
                    "attr::role::value", holder.role().anoncreds()
            );
            return holder.agent().credentials().get(wql).stream().findFirst();
        }

        private ObjectNode anoncredsOffer() {
            var offer = CredentialExchange.offer(connectionId, obj("indy", obj("cred_def_id", credDefId)));
            offer.set("credential_preview", obj(
                    "@type", "issue-credential/2.0/credential-preview",
                    "attributes", List.of(
                            obj("name", "role", "value", holder.role().anoncreds()),
                            obj("name", "holder_did", "value", subject()),
                            obj("name", "scope", "value", SCOPE),
                            obj("name", "issued_at", "value", now()))));
            return offer;
        }

        private ObjectNode jsonLdOffer() {
            var role = holder.role();
            return CredentialExchange.offer(connectionId, obj("ld_proof", obj(
                    "credential", obj(
                            "@context", List.of(VC_CONTEXT, ROLE_CONTEXT),
                            "type", List.of("VerifiableCredential", "RoleCredential"),
                            "issuer", issuer.did().sov(),
                            "issuanceDate", now(),
                            "credentialSchema", obj("id", ROLE_SCHEMA, "type", "JsonSchemaValidator2018"),
                            "credentialSubject", obj(
                                    "id", subject(),
                                    "type", role.actorType().term(),
                                    "role", role.term(),
                                    "scope", REPOSITORY)),
                    "options", obj("proofType", PROOF_TYPE))));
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
