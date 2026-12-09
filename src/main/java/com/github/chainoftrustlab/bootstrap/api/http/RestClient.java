package com.github.chainoftrustlab.bootstrap.api.http;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.Map;

public final class RestClient {
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String APPLICATION_JSON = "application/json";
    /// a call with a body can take long: creating a credential definition takes about a minute
    private static final Duration BODY_TIMEOUT = Duration.ofSeconds(180);

    private final String name;
    private final String host;
    private final Map<String, String> headers;
    private final Duration timeout;

    public RestClient(String name, String host, Map<String, String> headers, Duration timeout) {
        this.name = name;
        this.host = host;
        this.headers = Map.copyOf(headers);
        this.timeout = timeout;
    }

    public String name() {
        return name;
    }

    public String host() {
        return host;
    }

    public Response tryGet(String path) {
        return call("GET", path, null);
    }

    public JsonNode get(String path) {
        return expect("GET", path, null);
    }

    public JsonNode post(String path, JsonNode body) {
        return expect("POST", path, body);
    }

    public JsonNode delete(String path) {
        return expect("DELETE", path, null);
    }

    public Response call(String method, String path, JsonNode body) {
        var request = HttpRequest
                .newBuilder(URI.create("http://%s%s".formatted(host, path)))
                .timeout(body == null ? timeout : BODY_TIMEOUT);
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
