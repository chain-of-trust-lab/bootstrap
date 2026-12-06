package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.acapy.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.acapy.Connector;
import com.github.chainoftrustlab.bootstrap.acapy.CredentialExchange;
import com.github.chainoftrustlab.bootstrap.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.bootstrap.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Check;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
public enum RoleIssuance {
    INSTANCE;

    /// an agent that gets a role credential, on its connection from the issuer
    private record Holder(AgentAdmin agent, Did did, String connectionId) {
        String name() {
            return agent.name();
        }

        String subject() {
            return did.sov();
        }
    }

    public void run(Context context, LedgerSetup.Result ledger) {
        var agents = context.agents();
        var issuer = context.issuer();
        var holders = new ArrayList<RoleCredentialsFile.Holder>();
        for (var role : Role.values()) {
            var agent = agents.get(role.agent());
            var did = agents.publicDid(role.agent());
            System.out.printf("%s (%s): %s, %s%n", agent.name(), did, role.anoncreds(), role.actorType().term());

            var holder = new Holder(agent, did, Connector.connect(issuer, ledger.issuerDid(), agent, did));
            var anoncreds = ensureAnoncreds(issuer, ledger, holder, role);
            var jsonLd = ensureJsonLd(issuer, ledger, holder, role);
            holders.add(new RoleCredentialsFile.Holder(holder.name(), did, holder.connectionId(), anoncreds, jsonLd));
        }

        context.roleCredentials().write(ledger.issuerDid(), ledger.credDefId(), holders);
    }

    /// the holder's AnonCreds role credential, issued if it has none. The wallet must hold exactly what the role says
    private static AnonCredsCredential ensureAnoncreds(AgentAdmin issuer, LedgerSetup.Result ledger, Holder holder,
            Role role) {
        var credential = findOrIssue(holder, "indy", role.anoncreds(),
                () -> RoleCredentials.anoncreds(holder.agent(), ledger.credDefId(), role.anoncreds()),
                () -> issueAnoncreds(issuer, ledger, holder, role));
        new Check()
                .equal("role", credential.attr("role"), role.anoncreds())
                .equal("holder_did", credential.attr("holder_did"), holder.subject())
                .equal("scope", credential.attr("scope"), SCOPE)
                .present("issued_at", credential.attr("issued_at"))
                .orFail("%s holds an AnonCreds %s credential".formatted(holder.name(), role.anoncreds()));
        return credential;
    }

    /// the holder's JSON-LD role credential record, issued if it has none. The holder verifies the proof before it
    /// stores the credential
    private static W3cRecord ensureJsonLd(AgentAdmin issuer, LedgerSetup.Result ledger, Holder holder, Role role) {
        var issuerDid = ledger.issuerDid();
        var record = findOrIssue(holder, "ld_proof", role.term(),
                () -> RoleCredentials.jsonLd(holder.agent(), holder.subject(), role.term(), issuerDid),
                () -> issueJsonLd(issuer, issuerDid, holder, role));
        var vc = record.credValue();
        var credentialSubject = record.subject();
        new Check()
                .equal("@context", texts(vc.path("@context")), List.of(VC_CONTEXT, ROLE_CONTEXT))
                .equal("credentialSchema.id", vc.path("credentialSchema").path("id").asText(), ROLE_SCHEMA)
                .equal("credentialSubject.id", credentialSubject.path("id").asText(), holder.subject())
                // credentialSubject.type may come back as a one-item list
                .equal("credentialSubject.type", texts(credentialSubject.path("type")),
                        List.of(role.actorType().term()))
                .equal("credentialSubject.scope", credentialSubject.path("scope").asText(), REPOSITORY)
                .present("issuanceDate", vc.path("issuanceDate").asText())
                .equal("proof.type", vc.path("proof").path("type").asText(), PROOF_TYPE)
                .startsWith("proof.verificationMethod", vc.path("proof").path("verificationMethod").asText(),
                        "%s#".formatted(issuerDid.sov()))
                .orFail("%s holds a JSON-LD %s credential".formatted(holder.name(), role.term()));
        return record;
    }

    /// the credential the holder has, or else the one it has after an exchange in this format (indy or ld_proof)
    private static <T> T findOrIssue(Holder holder, String format, String role, Supplier<Optional<T>> find,
            Runnable issue) {
        var found = find.get();
        if (found.isPresent()) {
            System.out.printf("  %s credential exists%n", format);
            return found.get();
        }
        issue.run();
        return find.get().orElseThrow(
                () -> Fail.ofNoCredentialAfterExchange(holder.name(), format, role));
    }

    private static void issueAnoncreds(AgentAdmin issuer, LedgerSetup.Result ledger, Holder holder, Role role) {
        var offer = CredentialExchange.offer(holder.connectionId(),
                obj("indy", obj("cred_def_id", ledger.credDefId())));
        offer.set("credential_preview", obj(
                "@type", "issue-credential/2.0/credential-preview",
                "attributes", List.of(
                        obj("name", "role", "value", role.anoncreds()),
                        obj("name", "holder_did", "value", holder.subject()),
                        obj("name", "scope", "value", SCOPE),
                        obj("name", "issued_at", "value", now()))));
        new CredentialExchange(issuer, holder.agent(), holder.connectionId(), "indy").run(offer);
    }

    private static void issueJsonLd(AgentAdmin issuer, Did issuerDid, Holder holder, Role role) {
        var offer = CredentialExchange.offer(holder.connectionId(), obj("ld_proof", obj(
                "credential", obj(
                        "@context", List.of(VC_CONTEXT, ROLE_CONTEXT),
                        "type", List.of("VerifiableCredential", "RoleCredential"),
                        "issuer", issuerDid.sov(),
                        "issuanceDate", now(),
                        "credentialSchema", obj("id", ROLE_SCHEMA, "type", "JsonSchemaValidator2018"),
                        "credentialSubject", obj(
                                "id", holder.subject(),
                                "type", role.actorType().term(),
                                "role", role.term(),
                                "scope", REPOSITORY)),
                "options", obj("proofType", PROOF_TYPE))));
        new CredentialExchange(issuer, holder.agent(), holder.connectionId(), "ld_proof").run(offer);
    }

    private static String now() {
        return Instant.now()
                .truncatedTo(ChronoUnit.SECONDS)
                .toString();
    }
}
