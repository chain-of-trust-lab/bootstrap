package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.AcaPyFail;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. StartupTest.")
class StartupTest {
    private static final Reply READY = Reply.ok("{\"ready\": true}");

    private final VirtualTime time = new VirtualTime();

    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;
    private Context context;
    private final Startup target = Startup.INSTANCE;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        context = Agents.context(acapy, time, outputDir, "organization", "build");
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));
        acapy.on("build", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidBuild\"}}"));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN the ledger and every agent answer, WHEN run, THEN starts at once with every actor")
    @Test
    void test1() {
        // given
        acapy.on("ledger", "GET", "/status", READY);
        acapy.on("organization", "GET", "/status", Reply.ok("{}"));
        acapy.on("build", "GET", "/status", Reply.ok("{}"));

        // when
        var actual = target.run(context);

        // then
        then(actual.context()).isEqualTo(context);
        then(actual.actors().byRole()).containsOnlyKeys(Role.ORGANIZATION_ISSUER, Role.BUILDER);
        then(time.elapsed()).isZero();
    }

    @DisplayName("T2. GIVEN a ledger that is ready at the third check, WHEN run, THEN waits two intervals")
    @Test
    void test2() {
        // given
        var checks = new AtomicInteger();
        acapy.on("ledger", "GET", "/status", _ -> checks.incrementAndGet() < 3 ? Reply.status(503, "starting") : READY);
        acapy.on("organization", "GET", "/status", Reply.ok("{}"));
        acapy.on("build", "GET", "/status", Reply.ok("{}"));

        // when
        target.run(context);

        // then
        then(checks).hasValue(3);
        then(time.elapsed()).isEqualTo(Duration.ofSeconds(20));
    }

    @DisplayName("T3. GIVEN an agent that rejects the API key, WHEN run, THEN fails at once")
    @Test
    void test3() {
        // given
        acapy.on("ledger", "GET", "/status", READY);
        acapy.on("build", "GET", "/status", Reply.status(401, "{}"));
        acapy.on("organization", "GET", "/status", Reply.ok("{}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.run(context));

        // then
        then(actual).hasMessage(Fail.ofApiKeyRejected("build").getMessage());
        then(time.elapsed()).isZero();
    }

    @DisplayName("T4. GIVEN a ledger that is never ready, WHEN run, THEN fails after the startup timeout")
    @Test
    void test4() {
        // given
        acapy.on("ledger", "GET", "/status", Reply.ok("{\"ready\": false}"));

        // when
        var actual = catchThrowableOfType(AcaPyFail.class, () -> target.run(context));

        // then
        then(actual).hasMessage(AcaPyFail.ofTimeout(900, "ledger %s".formatted(acapy.host("ledger"))).getMessage());
    }
}
