package com.github.chainoftrustlab.bootstrap.steps;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.testing.StubAcaPy.Reply;
import java.nio.file.Path;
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
        // when
        var actual = catchThrowableOfType(Fail.class, () -> acapy.context(outputDir, "build", "project"));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent(Context.ISSUER).getMessage());
    }

    @DisplayName("T2. GIVEN configured agents, WHEN agents, issuer and project, THEN their admin APIs, sorted by name")
    @Test
    void test2() {
        // given
        var target = acapy.context(outputDir, "project", "organization", "build");

        // when, then
        then(target.agents()).containsOnlyKeys("build", "organization", "project");
        then(target.agents().firstKey()).isEqualTo("build");
        then(target.issuer().name()).isEqualTo("organization");
        then(target.project().name()).isEqualTo("project");
    }

    @DisplayName("T3. GIVEN an agent that is not configured, WHEN agent, THEN fails")
    @Test
    void test3() {
        // given
        var target = acapy.context(outputDir, "organization");

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.agent("deploy"));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("deploy").getMessage());
    }

    @DisplayName("T4. GIVEN an agent with a public DID, WHEN publicDid, THEN its DID")
    @Test
    void test4() {
        // given
        var target = acapy.context(outputDir, "organization");
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));

        // when
        var actual = target.publicDid("organization");

        // then
        then(actual).isEqualTo(new Did("DidO"));
    }

    @DisplayName("T5. GIVEN an agent without a public DID, WHEN publicDid, THEN fails")
    @Test
    void test5() {
        // given
        var target = acapy.context(outputDir, "organization");
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": null}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.publicDid("organization"));

        // then
        then(actual).hasMessage(Fail.ofNoPublicDid("organization").getMessage());
    }
}
