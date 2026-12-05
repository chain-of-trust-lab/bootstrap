package com.github.chainoftrustlab.bootstrap.steps;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Agents;
import com.github.chainoftrustlab.bootstrap.acapy.Connector;
import com.github.chainoftrustlab.bootstrap.acapy.CredentialExchange;
import com.github.chainoftrustlab.bootstrap.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.domain.Roles;
import com.github.chainoftrustlab.bootstrap.support.Check;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import com.github.chainoftrustlab.bootstrap.support.Outputs;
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
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// Step 2: connects the issuer to every other agent and issues each one its role credential twice, as an AnonCreds
/// credential and as a W3C JSON-LD credential (ld_proof). Existing connections and credentials are reused, an
/// interrupted exchange is resumed. Writes role-credentials.json.
public final class RoleIssuance {
    private final Agents agents;
    private final AgentAdmin issuer;
    private final Did issuerDid;
    private final String credDefId;
    private final Outputs outputs;

    public RoleIssuance(Agents agents, Did issuerDid, String credDefId, Outputs outputs) {
        this.agents = agents;
        this.issuer = agents.get(Roles.ISSUER);
        this.issuerDid = issuerDid;
        this.credDefId = credDefId;
        this.outputs = outputs;
    }

    public void run() {
        var credentials = Json.MAPPER.createArrayNode();
        for (var entry : Roles.BY_AGENT.entrySet()) {
            var holder = agents.get(entry.getKey());
            var role = entry.getValue();
            var holderDid = agents.publicDid(holder.name());
            var subject = holderDid.sov();
            System.out.println(holder.name() + " (" + holderDid + "): " + role.anoncreds() + ", " + role.actorType());

            var connectionId = Connector.connect(issuer, issuerDid, holder, holderDid);
            var anoncreds = ensureAnoncreds(holder, subject, role, connectionId);
            var jsonLd = ensureJsonLd(holder, subject, role, connectionId);
            credentials.add(summary(holder.name(), holderDid, connectionId, anoncreds, jsonLd));
        }

        outputs.write(Outputs.ROLE_CREDENTIALS, obj(
                "issuer_did", issuerDid.id(),
                "cred_def_id", credDefId,
                "json_ld_context", ROLE_CONTEXT,
                "json_ld_schema", ROLE_SCHEMA,
                "credentials", credentials));
    }

    /// the holder's AnonCreds role credential, issued if it has none. The wallet must hold exactly what the role says
    private AnonCredsCredential ensureAnoncreds(AgentAdmin holder, String subject, Role role, String connectionId) {
        var credential = findOrIssue(holder, "indy", role.anoncreds(),
                () -> RoleCredentials.anoncreds(holder, credDefId, role.anoncreds()),
                () -> issueAnoncreds(holder, subject, role.anoncreds(), connectionId));
        new Check()
                .equal("role", credential.attr("role"), role.anoncreds())
                .equal("holder_did", credential.attr("holder_did"), subject)
                .equal("scope", credential.attr("scope"), SCOPE)
                .present("issued_at", credential.attr("issued_at"))
                .orFail(holder.name() + " holds an AnonCreds " + role.anoncreds() + " credential");
        return credential;
    }

    /// the holder's JSON-LD role credential record, issued if it has none. The holder verifies the proof before it
    /// stores the credential
    private W3cRecord ensureJsonLd(AgentAdmin holder, String subject, Role role, String connectionId) {
        var record = findOrIssue(holder, "ld_proof", role.term(),
                () -> RoleCredentials.jsonLd(holder, subject, role.term(), issuerDid),
                () -> issueJsonLd(holder, subject, role, connectionId));
        var vc = record.credValue();
        var credentialSubject = record.subject();
        new Check()
                .equal("@context", texts(vc.path("@context")), List.of(VC_CONTEXT, ROLE_CONTEXT))
                .equal("credentialSchema.id", vc.path("credentialSchema").path("id").asText(), ROLE_SCHEMA)
                .equal("credentialSubject.id", credentialSubject.path("id").asText(), subject)
                // credentialSubject.type may come back as a one-item list
                .equal("credentialSubject.type", texts(credentialSubject.path("type")), List.of(role.actorType()))
                .equal("credentialSubject.scope", credentialSubject.path("scope").asText(), REPOSITORY)
                .present("issuanceDate", vc.path("issuanceDate").asText())
                .equal("proof.type", vc.path("proof").path("type").asText(), PROOF_TYPE)
                .startsWith("proof.verificationMethod", vc.path("proof").path("verificationMethod").asText(),
                        issuerDid.sov() + "#")
                .orFail(holder.name() + " holds a JSON-LD " + role.term() + " credential");
        return record;
    }

    /// the credential the holder has, or else the one it has after an exchange in this format (indy or ld_proof)
    private static <T> T findOrIssue(AgentAdmin holder, String format, String role, Supplier<Optional<T>> find,
            Runnable issue) {
        var found = find.get();
        if (found.isPresent()) {
            System.out.println("  " + format + " credential exists");
            return found.get();
        }
        issue.run();
        return find.get().orElseThrow(
                () -> new Fail(holder.name() + " has no " + format + " " + role + " credential after the exchange"));
    }

    private void issueAnoncreds(AgentAdmin holder, String subject, String role, String connectionId) {
        var offer = CredentialExchange.offer(connectionId, obj("indy", obj("cred_def_id", credDefId)));
        offer.set("credential_preview", obj(
                "@type", "issue-credential/2.0/credential-preview",
                "attributes", List.of(
                        obj("name", "role", "value", role),
                        obj("name", "holder_did", "value", subject),
                        obj("name", "scope", "value", SCOPE),
                        obj("name", "issued_at", "value", now()))));
        new CredentialExchange(issuer, holder, connectionId, "indy").run(offer);
    }

    private void issueJsonLd(AgentAdmin holder, String subject, Role role, String connectionId) {
        var offer = CredentialExchange.offer(connectionId, obj("ld_proof", obj(
                "credential", obj(
                        "@context", List.of(VC_CONTEXT, ROLE_CONTEXT),
                        "type", List.of("VerifiableCredential", "RoleCredential"),
                        "issuer", issuerDid.sov(),
                        "issuanceDate", now(),
                        "credentialSchema", obj("id", ROLE_SCHEMA, "type", "JsonSchemaValidator2018"),
                        "credentialSubject", obj(
                                "id", subject,
                                "type", role.actorType(),
                                "role", role.term(),
                                "scope", REPOSITORY)),
                "options", obj("proofType", PROOF_TYPE))));
        new CredentialExchange(issuer, holder, connectionId, "ld_proof").run(offer);
    }

    /// what role-credentials.json says about one holder
    private static ObjectNode summary(String holder, Did holderDid, String connectionId, AnonCredsCredential anoncreds,
            W3cRecord jsonLd) {
        var vc = jsonLd.credValue();
        var credentialSubject = jsonLd.subject();
        return obj(
                "agent", holder,
                "did", holderDid.id(),
                "connection_id", connectionId,
                "anoncreds", obj(
                        "credential_id", anoncreds.referent(),
                        "role", anoncreds.attr("role"),
                        "scope", anoncreds.attr("scope"),
                        "issued_at", anoncreds.attr("issued_at")),
                "json_ld", obj(
                        "record_id", jsonLd.recordId(),
                        "role", credentialSubject.path("role").asText(),
                        "type", texts(credentialSubject.path("type")).getFirst(),
                        "scope", credentialSubject.path("scope").asText(),
                        "issuance_date", vc.path("issuanceDate").asText()));
    }

    private static String now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
