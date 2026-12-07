package com.github.chainoftrustlab.bootstrap.api.acapy.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.api.http.RestClient;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.List;
import java.util.Optional;

import static com.github.chainoftrustlab.bootstrap.support.Json.firstText;
import static com.github.chainoftrustlab.bootstrap.support.Json.hasValue;
import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static com.github.chainoftrustlab.bootstrap.support.Json.texts;

/// /credential-definitions (legacy endpoints, as for {@link Schemas})
public final class CredentialDefinitions {
    private final RestClient rest;

    CredentialDefinitions(RestClient rest) {
        this.rest = rest;
    }

    /// POST /credential-definitions: the id of the new credential definition. Fails with what to rebuild when the
    /// wallet and the ledger do not match
    public String post(String schemaId, String tag, boolean supportRevocation) {
        var sent = rest.call("POST", "/credential-definitions",
                obj("schema_id", schemaId, "tag", tag, "support_revocation", supportRevocation));

        if (!sent.ok()) {
            if (sent.body().contains("but not on ledger")) throw Fail.ofCredDefFromPreviousLedger(rest.name());
            if (sent.body().contains("but not in wallet")) throw Fail.ofCredDefKeyNotInWallet(rest.name());
            throw Fail.ofCredDefFailed(sent.status(), sent.body());
        }

        var credDefId = firstText(sent.json(), "/credential_definition_id", "/sent/credential_definition_id");
        if (credDefId.isEmpty()) throw Fail.ofNoCredDefId(sent.body());
        return credDefId;
    }

    /// GET /credential-definitions/created: the ids this agent wrote for the schema, as its wallet remembers them
    public List<String> created(String schemaId, String issuerDid) {
        var query = Query.of("schema_id", schemaId, "issuer_did", issuerDid);
        var response = rest.get("/credential-definitions/created%s".formatted(query));
        return texts(response.path("credential_definition_ids"));
    }

    /// GET /credential-definitions/{id}: the credential definition, if it is on the current ledger
    public Optional<JsonNode> get(String credDefId) {
        var response = rest.tryGet("/credential-definitions/%s".formatted(credDefId));

        if (!response.ok()) return Optional.empty();

        var credDef = response.json().path("credential_definition");
        return hasValue(credDef) ? Optional.of(credDef) : Optional.empty();
    }
}
