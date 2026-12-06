package com.github.chainoftrustlab.bootstrap.http;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.Map;

/// A client for a JSON REST API at http://<host>, which sends the same headers with every request.
///
/// The headers can hold secrets: they are never printed, not even by {@link #toString()}.
public class RestClient {
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String APPLICATION_JSON = "application/json";

    private final String name;
    private final String host;
    private final Map<String, String> headers;

    /// @param name what failures call the API, e.g. the agent's name
    public RestClient(String name, String host, Map<String, String> headers) {
        this.name = name;
        this.host = host;
        this.headers = Map.copyOf(headers);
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

    /// any call, with or without a JSON body: the caller checks the response
    public Response call(String method, String path, JsonNode body) {
        var request = HttpRequest.newBuilder(URI.create("http://%s%s".formatted(host, path)))
                .timeout(Duration.ofSeconds(body == null ? 30 : 180));
        headers.forEach(request::header);
        if (body == null) {
            request.method(method, BodyPublishers.noBody());
        } else {
            request.header(CONTENT_TYPE, APPLICATION_JSON)
                    .method(method, BodyPublishers.ofString(body.toString()));
        }
        return Response.send(request.build());
    }

    private JsonNode expect(String method, String path, JsonNode body) {
        var response = call(method, path, body);
        if (!response.ok()) {
            // the query string can be long (a WQL query): the path is enough to find the call
            var call = "%s %s".formatted(method, path.split("\\?", 2)[0]);
            throw Fail.ofCallFailed(name, call, response.status(), response.body());
        }
        return response.json();
    }

    @Override
    public String toString() {
        return host;
    }
}
