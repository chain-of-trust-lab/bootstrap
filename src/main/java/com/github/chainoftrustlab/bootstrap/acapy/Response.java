package com.github.chainoftrustlab.bootstrap.acapy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;

/// An HTTP response. Status 0 means the request did not reach the server, and the body holds the reason.
public record Response(int status, String body) {
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static Response send(HttpRequest request) {
        try {
            var response = HTTP.send(request, BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (IOException e) {
            return new Response(0, e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Fail("interrupted");
        }
    }

    public boolean ok() {
        return status == 200;
    }

    public JsonNode json() {
        try {
            return Json.MAPPER.readTree(body);
        } catch (JsonProcessingException e) {
            throw new Fail("expected JSON, got: " + body);
        }
    }
}
