package com.github.chainoftrustlab.bootstrap.api.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;

public record Response(int status, String body) {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final int NO_STATUS = 0;

    public static Response send(HttpRequest request) {
        try {
            var response = HTTP.send(request, BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (IOException e) {
            return unreachable(e);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            throw Fail.ofInterrupted();
        }
    }

    static Response unreachable(IOException e) {
        return new Response(NO_STATUS, e.toString());
    }

    public boolean reached() {
        return status != NO_STATUS;
    }

    public boolean ok() {
        return status == 200;
    }

    public JsonNode json() {
        try {
            return Json.MAPPER.readTree(body);
        } catch (JsonProcessingException _) {
            throw Fail.ofNotJson(body);
        }
    }
}
