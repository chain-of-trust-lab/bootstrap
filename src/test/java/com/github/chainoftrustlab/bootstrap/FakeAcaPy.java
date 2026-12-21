package com.github.chainoftrustlab.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.chainoftrustlab.acapy.support.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.chainoftrustlab.acapy.support.Json.obj;

final class FakeAcaPy implements AutoCloseable {
    static final List<String> LABELS = List.of("verified", "peer");
    static final List<String> AGENTS = agents();
    static final String ROLE_TYPE = "https://chain-of-trust-lab.github.io/contexts/role/v1#RoleCredential";

    private final HttpServer server;
    private final AtomicInteger ids = new AtomicInteger();
    private final Map<String, Wallet> wallets = new HashMap<>();
    private final Map<String, JsonNode> schemas = new HashMap<>();
    private final Map<String, JsonNode> credDefs = new HashMap<>();

    static final class Wallet {
        final List<ObjectNode> connections = new ArrayList<>();
        final List<ObjectNode> anoncreds = new ArrayList<>();
        final List<ObjectNode> w3c = new ArrayList<>();
        final List<ObjectNode> exchanges = new ArrayList<>();
        final List<ObjectNode> presentations = new ArrayList<>();
    }

    FakeAcaPy() throws IOException {
        AGENTS.forEach(a -> wallets.put(a, new Wallet()));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    /// `Did` and the agent's labels, capitalized: `build.verified` holds `DidBuildVerified`
    static String did(String agent) {
        var did = new StringBuilder("Did");
        for (var label : agent.split("\\.")) did.append(label.substring(0, 1).toUpperCase()).append(label.substring(1));
        return did.toString();
    }

    /// the agents the agent has a connection with, by their DIDs
    synchronized List<String> connectedTo(String agent) {
        return wallets.get(agent).connections.stream()
                .map(c -> c.path("their_did").asText().replace("did:sov:", ""))
                .map(did -> AGENTS.stream().filter(a -> did(a).equals(did)).findFirst().orElseThrow())
                .toList();
    }

    private static List<String> agents() {
        var agents = new ArrayList<String>();
        agents.add("organization");
        for (var label : LABELS) {
            for (var role : List.of("repository", "maintainer", "gatekeeper", "build", "test", "publish", "deploy")) {
                agents.add(role + "." + label);
            }
        }
        return List.copyOf(agents);
    }

    static String key(String agent) {
        return "key-" + agent;
    }

    synchronized void forgetConnections(String agent) {
        wallets.get(agent).connections.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private String next(String prefix) {
        return prefix + ids.incrementAndGet();
    }

    private String now() {
        return "2026-12-05T00:%06d".formatted(ids.incrementAndGet());
    }

    private synchronized void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var host = exchange.getRequestHeaders().getFirst("Host");
            var agent = host.substring(0, host.lastIndexOf(".test"));
            var method = exchange.getRequestMethod();
            var path = exchange.getRequestURI().getPath();
            var query = query(exchange.getRequestURI().getRawQuery());
            var bytes = exchange.getRequestBody().readAllBytes();
            var body = bytes.length == 0 ? null : Json.MAPPER.readTree(bytes);
            int status = 200;
            JsonNode reply;
            if (agent.equals("ledger")) {
                reply = obj("ready", true);
            } else if (!key(agent).equals(exchange.getRequestHeaders().getFirst("X-API-Key"))) {
                status = 401;
                reply = obj();
            } else {
                reply = route(agent, method, path, query, body);
                if (reply == null) {
                    status = 404;
                    reply = obj("error", "fake: unknown " + method + " " + path);
                }
            }
            var out = Json.MAPPER.writeValueAsBytes(reply);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, out.length);
            exchange.getResponseBody().write(out);
        }
    }

    private JsonNode route(String agent, String method, String path, Map<String, String> q, JsonNode body) {
        var wallet = wallets.get(agent);
        switch (path) {
            case "/status" -> {
                return obj();
            }
            case "/status/config" -> {
                return obj("config", obj("debug.auto_respond_credential_offer", true, "debug.auto_store_credential", true));
            }
            case "/wallet/did/public" -> {
                return obj("result", obj("did", did(agent)));
            }
            case "/ledger/did-verkey" -> {
                return obj("verkey", "verkey");
            }
            case "/schemas/created" -> {
                return obj("schema_ids", List.copyOf(schemas.keySet()));
            }
            case "/schemas" -> {
                var id = did(agent) + ":2:" + body.path("schema_name").asText() + ":" + body.path("schema_version").asText();
                schemas.put(id, body);
                return obj("sent", obj("schema_id", id));
            }
            case "/credential-definitions/created" -> {
                return obj("credential_definition_ids", credDefs.keySet().stream()
                        .filter(id -> id.startsWith(q.getOrDefault("issuer_did", "") + ":"))
                        .toList());
            }
            case "/credential-definitions" -> {
                var id = did(agent) + ":3:CL:1:" + body.path("tag").asText();
                credDefs.put(id, body);
                return obj("sent", obj("credential_definition_id", id));
            }
            case "/connections" -> {
                var their = q.get("their_public_did");
                return obj("results", wallet.connections.stream()
                        .filter(c -> their == null || their.equals(c.path("their_public_did").asText()))
                        .toList());
            }
            case "/didexchange/create-request" -> {
                return createRequest(agent, q.get("their_public_did"));
            }
            case "/credentials" -> {
                var wql = readTree(q.get("wql"));
                var role = wql.path("attr::role::value").asText();
                var credDefId = wql.path("cred_def_id").asText();
                return obj("results", wallet.anoncreds.stream()
                        .filter(c -> c.path("attrs").path("role").asText().equals(role))
                        .filter(c -> c.path("cred_def_id").asText().equals(credDefId))
                        .toList());
            }
            case "/credentials/w3c" -> {
                var subjects = Json.texts(body.path("subject_ids"));
                return obj("results", wallet.w3c.stream()
                        .filter(r -> subjects.contains(r.path("cred_value").path("credentialSubject").path("id").asText()))
                        .toList());
            }
            case "/issue-credential-2.0/send-offer" -> {
                return sendOffer(agent, body);
            }
            case "/issue-credential-2.0/records" -> {
                return obj("results", wallet.exchanges.stream()
                        .filter(r -> matches(r.path("cred_ex_record"), q, "thread_id", "connection_id"))
                        .toList());
            }
            case "/present-proof-2.0/records" -> {
                return obj("results", wallet.presentations.stream()
                        .filter(r -> matches(r, q, "connection_id", "state"))
                        .toList());
            }
            default -> {}
        }
        if (method.equals("GET") && path.startsWith("/schemas/")) {
            return obj("schema", schemas.get(path.substring("/schemas/".length())));
        }
        if (method.equals("GET") && path.startsWith("/credential-definitions/")) {
            return obj("credential_definition", credDefs.get(path.substring("/credential-definitions/".length())));
        }
        if (method.equals("DELETE") && path.startsWith("/connections/")) {
            var id = path.substring("/connections/".length());
            wallet.connections.removeIf(c -> c.path("connection_id").asText().equals(id));
            return obj();
        }
        if (path.startsWith("/present-proof-2.0/records/") && path.endsWith("/send-presentation")) {
            return sendPresentation(agent, path.split("/")[3], body);
        }
        return null;
    }

    private JsonNode createRequest(String agent, String theirPublicDid) {
        var other = AGENTS.stream()
                .filter(a -> ("did:sov:" + did(a)).equals(theirPublicDid))
                .findFirst()
                .orElseThrow();
        var connectionId = next("connection-");
        wallets.get(agent).connections.add(obj("connection_id", connectionId, "state", "completed",
                "their_did", did(other), "their_public_did", theirPublicDid, "created_at", now()));
        wallets.get(other).connections.add(obj("connection_id", next("connection-"), "state", "active",
                "their_did", "did:sov:" + did(agent), "created_at", now()));
        if (other.startsWith("repository.")) {
            var descriptors = List.of(roleDescriptor("organization", "organization"), roleDescriptor("repository", other));
            wallets.get(agent).presentations.add(obj("pres_ex_id", next("pres-"), "state", "request-received",
                    "connection_id", connectionId, "created_at", now(), "fake_verifier", other,
                    "by_format", obj("pres_request", obj("dif", obj("presentation_definition", obj(
                            "input_descriptors", descriptors))))));
        }
        return obj();
    }

    private static ObjectNode roleDescriptor(String id, String issuer) {
        return obj("id", id, "schema", List.of(obj("uri", ROLE_TYPE)), "constraints", obj("fields", List.of(
                obj("path", List.of("$.issuer"), "filter", obj("type", "string", "const", "did:sov:" + did(issuer))))));
    }

    private JsonNode sendOffer(String issuer, JsonNode offer) {
        var connectionId = offer.path("connection_id").asText();
        var connection = wallets.get(issuer).connections.stream()
                .filter(c -> c.path("connection_id").asText().equals(connectionId))
                .findFirst()
                .orElseThrow();
        var theirDid = connection.path("their_public_did").asText(connection.path("their_did").asText());
        var holder = AGENTS.stream()
                .filter(a -> ("did:sov:" + did(a)).equals(theirDid))
                .findFirst()
                .orElseThrow();
        var thread = next("thread-");
        String format;
        if (offer.path("filter").has("indy")) {
            format = "indy";
            var attrs = Json.MAPPER.createObjectNode();
            offer.path("credential_preview").path("attributes")
                    .forEach(a -> attrs.put(a.path("name").asText(), a.path("value").asText()));
            var credDefId = offer.path("filter").path("indy").path("cred_def_id").asText();
            wallets.get(holder).anoncreds.add(obj("referent", next("referent-"), "cred_def_id", credDefId, "attrs", attrs));
        } else {
            format = "ld_proof";
            var vc = offer.path("filter").path("ld_proof").path("credential").deepCopy();
            ((ObjectNode) vc).set("proof", obj("type", "Ed25519Signature2018",
                    "verificationMethod", vc.path("issuer").asText() + "#key-1"));
            wallets.get(holder).w3c.add(obj("record_id", next("record-"), "cred_value", vc));
        }
        for (var side : List.of(issuer, holder)) {
            wallets.get(side).exchanges.add(obj("cred_ex_record", obj("cred_ex_id", next("cred-ex-"),
                    "thread_id", thread, "state", "done", "connection_id", connectionId, "created_at", now(),
                    "by_format", obj("cred_offer", obj(format, obj())))));
        }
        return obj("thread_id", thread);
    }

    private JsonNode sendPresentation(String agent, String presExId, JsonNode body) {
        var wallet = wallets.get(agent);
        var request = wallet.presentations.stream()
                .filter(r -> r.path("pres_ex_id").asText().equals(presExId))
                .findFirst()
                .orElseThrow();
        request.put("state", "presentation-sent");
        if (!body.path("dif").path("issuer_id").asText().equals("did:sov:" + did(agent))) return null;
        var recordIds = body.path("dif").path("record_ids");
        for (var descriptor : List.of("organization", "repository")) {
            var recordId = recordIds.path(descriptor).path(0).asText();
            var record = wallet.w3c.stream()
                    .filter(r -> r.path("record_id").asText().equals(recordId))
                    .findFirst()
                    .orElseThrow();
            wallets.get(request.path("fake_verifier").asText()).w3c.add(record.deepCopy());
        }
        return obj();
    }

    private static boolean matches(JsonNode record, Map<String, String> query, String... fields) {
        for (var field : fields) {
            if (query.containsKey(field) && !query.get(field).equals(record.path(field).asText())) return false;
        }
        return true;
    }

    private static Map<String, String> query(String raw) {
        var query = new HashMap<String, String>();
        if (raw == null) return query;
        for (var pair : raw.split("&")) {
            var parts = pair.split("=", 2);
            query.put(parts[0], URLDecoder.decode(parts.length > 1 ? parts[1] : "", StandardCharsets.UTF_8));
        }
        return query;
    }

    private static JsonNode readTree(String json) {
        try {
            return Json.MAPPER.readTree(json);
        } catch (IOException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
