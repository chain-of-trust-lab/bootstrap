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

/// /schemas
///
/// Agents use wallet-type askar, so these are the legacy endpoints. The /anoncreds/* endpoints return 403 unless
/// wallet-type is askar-anoncreds.
public final class Schemas {
    private final RestClient rest;

    Schemas(RestClient rest) {
        this.rest = rest;
    }

    /// POST /schemas: the id of the new schema
    public String post(String name, String version, List<String> attributes) {
        var body = obj(
                "schema_name", name,
                "schema_version", version,
                "attributes", attributes
        );
        var sent = rest.post("/schemas", body);
        var schemaId = firstText(sent, "/schema_id", "/sent/schema_id");

        if (schemaId.isEmpty()) throw Fail.ofNoSchemaId(sent);

        return schemaId;
    }

    /// GET /schemas/created: the ids of the schemas this agent wrote, as its wallet remembers them
    public List<String> created(String issuerDid, String name, String version) {
        var query = Query.of(
                "schema_issuer_did", issuerDid,
                "schema_name", name,
                "schema_version", version
        );
        var response = rest.get("/schemas/created%s".formatted(query));
        return texts(response.path("schema_ids"));
    }

    /// GET /schemas/{id}: the schema, if it is on the current ledger
    public Optional<JsonNode> get(String schemaId) {
        var response = rest.tryGet("/schemas/%s".formatted(schemaId));

        if (!response.ok()) return Optional.empty();

        var schema = response.json().path("schema");
        return hasValue(schema) ? Optional.of(schema) : Optional.empty();
    }
}
