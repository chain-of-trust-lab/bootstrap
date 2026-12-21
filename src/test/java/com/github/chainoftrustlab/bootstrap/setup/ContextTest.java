package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
import java.nio.file.Path;
import java.util.SortedMap;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. ContextTest.")
class ContextTest {
    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN admin keys without the organization, WHEN of, THEN fails before any call")
    @Test
    void test1() {
        // given
        var keys = Agents.context(acapy, outputDir).config().adminKeys();
        var withoutOrganization = new TreeMap<>(keys);
        withoutOrganization.remove("organization");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> of(withoutOrganization));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("organization").getMessage());
        then(acapy.calls("organization", "GET", "/status")).isEmpty();
    }

    @DisplayName("T2. WHEN of, THEN the organization and every agent of every target app")
    @Test
    void test2() {
        // given
        var keys = Agents.context(acapy, outputDir).config().adminKeys();

        // when
        var target = of(keys);

        // then
        then(target.agents().keySet()).containsExactly(
                "organization",
                "repository.verified",
                "maintainer.verified",
                "gatekeeper.verified",
                "build.verified",
                "test.verified",
                "publish.verified",
                "deploy.verified",
                "repository.peer",
                "maintainer.peer",
                "gatekeeper.peer",
                "build.peer",
                "test.peer",
                "publish.peer",
                "deploy.peer"
        );
        then(target.agents().get("build.peer").host()).isEqualTo(acapy.host("build.peer"));
    }

    @DisplayName("T3. GIVEN no key for an agent of a target app, WHEN of, THEN fails naming the agent and the target app")
    @Test
    void test3() {
        // given
        var keys = new TreeMap<>(Agents.context(acapy, outputDir).config().adminKeys());
        keys.remove("gatekeeper.peer");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> of(keys));

        // then
        then(actual).hasMessage(Fail.ofMissingAdminKey("gatekeeper.peer", TargetApp.PEER).getMessage());
    }

    private Context of(SortedMap<String, String> keys) {
        return Context.of(new Config(acapy.host("ledger"), acapy.domain(), outputDir, keys), new VirtualTime());
    }
}
