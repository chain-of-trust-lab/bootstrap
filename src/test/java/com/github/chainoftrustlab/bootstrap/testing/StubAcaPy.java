package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.setup.Actor;
import com.github.chainoftrustlab.bootstrap.setup.Actors;
import com.github.chainoftrustlab.bootstrap.setup.Context;
import com.github.chainoftrustlab.bootstrap.support.Wait;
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

public final class StubAcaPy implements AutoCloseable {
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

    public AgentAdmin admin(String agent) {
        return new AgentAdmin(agent, domain(), "key-%s".formatted(agent));
    }

    public Actor actor(Role role, String did) {
        return new Actor(role, admin(role.agent()), new Did(did));
    }

    public Actors actors(Actor... actors) {
        var byRole = new LinkedHashMap<Role, Actor>();
        for (var actor : actors) byRole.put(actor.role(), actor);

        return new Actors(byRole);
    }

    /// scripts GET /connections of the agent: one active connection per DID, filtered by their_public_did when asked
    public StubAcaPy connected(String agent, Map<Did, String> connectionIdsByTheirDid) {
        return on(agent, "GET", "/connections", call -> {
            var theirDid = call.query().get("their_public_did");
            var connections = connectionIdsByTheirDid.entrySet()
                    .stream()
                    .filter(e -> theirDid == null || e.getKey().matches(theirDid))
                    .map(e -> "{\"connection_id\": \"%s\", \"state\": \"active\", \"their_did\": \"%s\", \"created_at\": \"1\"}"
                            .formatted(e.getValue(), e.getKey().sov()))
                    .toList();
            return Reply.ok("{\"results\": [%s]}".formatted(String.join(",", connections)));
        });
    }

    public String host(String agent) {
        return "%s.%s".formatted(agent, domain());
    }

    public Context context(Path outputDir, String... agents) {
        return context(new VirtualTime(), outputDir, agents);
    }

    public Context context(Wait.Time time, Path outputDir, String... agents) {
        var keys = new TreeMap<String, String>();
        for (var agent : agents) keys.put(agent, "key-%s".formatted(agent));

        return Context.of(new Config(host("ledger"), domain(), outputDir, keys), time);
    }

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
