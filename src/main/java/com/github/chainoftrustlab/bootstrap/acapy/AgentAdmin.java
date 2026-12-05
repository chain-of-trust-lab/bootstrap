package com.github.chainoftrustlab.bootstrap.acapy;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.List;

/// The admin API of one agent, at http://<name>.<domain>.
///
/// The API key goes in a header of this process's own request, so it never shows up in a process list. It is never
/// printed.
public final class AgentAdmin {
    private final String name;
    private final String host;
    private final String apiKey;

    public AgentAdmin(String name, String domain, String apiKey) {
        this.name = name;
        this.host = name + "." + domain;
        this.apiKey = apiKey;
    }

    public String name() {
        return name;
    }

    public String host() {
        return host;
    }

    /// a call that may fail: the caller checks the response
    public Response tryGet(String path) {
        return call("GET", path, null);
    }

    // calls that must succeed: they return the JSON body

    public JsonNode get(String path) {
        return expect("GET", path, null);
    }

    public JsonNode post(String path, JsonNode body) {
        return expect("POST", path, body);
    }

    public JsonNode delete(String path) {
        return expect("DELETE", path, null);
    }

    /// the "results" of a GET, read as this type
    public <T> List<T> results(String path, Class<T> type) {
        return Json.list(get(path).path("results"), type);
    }

    /// the agent's public DID, or "" if it has none
    public String publicDid() {
        return get("/wallet/did/public").path("result").path("did").asText("");
    }

    /// true once the admin API answers. A rejected API key will not get better by waiting, so it fails
    public boolean ready() {
        var status = tryGet("/status").status();
        if (status == 401) {
            throw new Fail(name + ": admin API rejected the API key (check admin_api_key in 03.agents/terraform.tfvars)");
        }
        return status == 200;
    }

    private JsonNode expect(String method, String path, JsonNode body) {
        var response = call(method, path, body);
        if (!response.ok()) {
            // the query string can be long (a WQL query): the path is enough to find the call
            var call = method + " " + path.split("\\?", 2)[0];
            throw new Fail(name + ": " + call + " failed (" + response.status() + "): " + response.body());
        }
        return response.json();
    }

    public Response call(String method, String path, JsonNode body) {
        var request = HttpRequest.newBuilder(URI.create("http://" + host + path))
                .timeout(Duration.ofSeconds(body == null ? 30 : 180))
                .header("X-API-Key", apiKey);
        if (body == null) {
            request.method(method, BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, BodyPublishers.ofString(body.toString()));
        }
        return Response.send(request.build());
    }

    @Override
    public String toString() {
        return host;
    }
}
