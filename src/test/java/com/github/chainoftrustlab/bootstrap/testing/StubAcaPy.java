package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.steps.Context;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/// A scripted ACA-Py admin API for unit tests: each test says what an agent answers to a call, and checks the calls it
/// received. <agent>.test resolves to 127.0.0.1 through the hosts file the Gradle test task sets. A call without a
/// script gets 404.
public final class StubAcaPy implements AutoCloseable {
    /// one request as the agent received it
    public record Call(
            String agent,
            String method,
            String path,
            Map<String, String> query,
            String apiKey,
            String contentType,
            String body
    ) {}

    public record Reply(int status, String body) {
        public static Reply ok(String json) {
            return new Reply(200, json);
        }
    }

    private final HttpServer server;
    private final Map<String, Function<Call, Reply>> scripts = new ConcurrentHashMap<>();
    private final List<Call> calls = new ArrayList<>();

    public StubAcaPy() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", this::handle);
        server.start();
    }

    /// the admin API of this agent, with the API key key-<agent>
    public AgentAdmin admin(String agent) {
        return new AgentAdmin(agent, domain(), "key-%s".formatted(agent));
    }

    /// <agent>.test:<port>, where this stub answers as the agent ("ledger" for the ledger)
    public String host(String agent) {
        return "%s.%s".formatted(agent, domain());
    }

    /// a run's context with these agents, the ledger at ledger.test, and the output files in this directory
    public Context context(Path outputDir, String... agents) {
        var keys = new TreeMap<String, String>();
        for (var agent : agents) keys.put(agent, "key-%s".formatted(agent));

        return Context.of(new Config(host("ledger"), domain(), outputDir, keys));
    }

    /// test:<port>: the agents domain the stub answers for
    public String domain() {
        return "test:%d".formatted(server.getAddress().getPort());
    }

    public StubAcaPy on(String agent, String method, String path, Reply reply) {
        return on(agent, method, path, _ -> reply);
    }

    public StubAcaPy on(String agent, String method, String path, Function<Call, Reply> reply) {
        scripts.put(key(agent, method, path), reply);
        return this;
    }

    public synchronized List<Call> calls(String agent, String method, String path) {
        return calls.stream()
                .filter(c -> c.agent().equals(agent) && c.method().equals(method) && c.path().equals(path))
                .toList();
    }

    /// the only call to this endpoint
    public Call call(String agent, String method, String path) {
        var matching = calls(agent, method, path);
        if (matching.size() != 1) throw new AssertionError("expected one %s, got %d".formatted(key(agent, method, path), matching.size()));

        return matching.getFirst();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var call = new Call(
                    exchange.getRequestHeaders().getFirst("Host").split("\\.")[0],
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    query(exchange.getRequestURI().getRawQuery()),
                    exchange.getRequestHeaders().getFirst("X-API-Key"),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
            );
            synchronized (this) {
                calls.add(call);
            }

            var script = scripts.get(key(call.agent(), call.method(), call.path()));
            var reply = script == null ? new Reply(404, "{}") : script.apply(call);

            var out = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(reply.status(), out.length == 0 ? -1 : out.length);
            exchange.getResponseBody().write(out);
        }
    }

    private static String key(String agent, String method, String path) {
        return "%s %s %s".formatted(agent, method, path);
    }

    private static Map<String, String> query(String raw) {
        var query = new LinkedHashMap<String, String>();
        if (raw == null) return query;

        for (var pair : raw.split("&")) {
            var parts = pair.split("=", 2);
            query.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }

        return query;
    }
}
