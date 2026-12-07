package com.github.chainoftrustlab.bootstrap.api.http;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.github.chainoftrustlab.bootstrap.support.Json.obj;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RestClientTest.")
class RestClientTest {
    private StubAcaPy server;
    private RestClient target;

    @BeforeEach
    void setup() {
        server = new StubAcaPy();
        target = new RestClient("build", server.host("build"), Map.of("X-API-Key", "secret"), Duration.ofSeconds(5));
    }

    @AfterEach
    void close() {
        server.close();
    }

    @DisplayName("T1. GIVEN headers, WHEN get, THEN sends them with no body and returns the JSON")
    @Test
    void test1() {
        // given
        server.on("build", "GET", "/status", Reply.ok("{\"version\": \"1.6.2\"}"));

        // when
        var actual = target.get("/status");

        // then
        then(actual.path("version").asText()).isEqualTo("1.6.2");
        var call = server.call("build", "GET", "/status");
        then(call.apiKey()).isEqualTo("secret");
        then(call.contentType()).isNull();
        then(call.body()).isEmpty();
    }

    @DisplayName("T2. GIVEN a JSON body, WHEN post, THEN sends it as application/json")
    @Test
    void test2() {
        // given
        server.on("build", "POST", "/schemas", Reply.ok("{}"));

        // when
        target.post("/schemas", obj("schema_name", "RoleCredential"));

        // then
        var call = server.call("build", "POST", "/schemas");
        then(call.contentType()).isEqualTo("application/json");
        then(call.body()).isEqualTo("{\"schema_name\":\"RoleCredential\"}");
    }

    @DisplayName("T3. GIVEN a call that fails, WHEN get with a query, THEN fails with the method and the path, without the query")
    @Test
    void test3() {
        // given
        server.on("build", "GET", "/credentials", new Reply(500, "{\"detail\": \"boom\"}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.get("/credentials?wql=%7B%22long%22%3A1%7D"));

        // then
        then(actual).hasMessage(Fail.ofCallFailed("build", "GET /credentials", 500, "{\"detail\": \"boom\"}").getMessage());
    }

    @DisplayName("T4. GIVEN a call that fails, WHEN tryGet, THEN returns the response for the caller to check")
    @Test
    void test4() {
        // given
        server.on("build", "GET", "/status", new Reply(503, "{}"));

        // when
        var actual = target.tryGet("/status");

        // then
        then(actual.ok()).isFalse();
        then(actual.status()).isEqualTo(503);
    }

    @DisplayName("T5. WHEN delete, THEN sends a DELETE")
    @Test
    void test5() {
        // given
        server.on("build", "DELETE", "/connections/c1", Reply.ok("{}"));

        // when
        target.delete("/connections/c1");

        // then
        server.call("build", "DELETE", "/connections/c1");
    }

    @DisplayName("T6. WHEN toString, THEN only the host, never a header")
    @Test
    void test6() {
        // when
        var actual = target.toString();

        // then
        then(actual).isEqualTo(server.host("build")).doesNotContain("secret");
    }
}
