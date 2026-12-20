package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.testing.Agents;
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
        var actual = catchThrowableOfType(Fail.class, () -> Agents.context(acapy, outputDir, "build", "repository"));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("organization").getMessage());
        then(acapy.calls("organization", "GET", "/status")).isEmpty();
    }

    @DisplayName("T2. GIVEN configured agents, WHEN of, THEN their admin APIs, sorted by name")
    @Test
    void test2() {
        // when
        var target = Agents.context(acapy, outputDir, "repository", "organization", "build");

        // then
        then(target.agents()).containsOnlyKeys("build", "organization", "repository");
        then(target.agents().firstKey()).isEqualTo("build");
        then(target.agents().get("repository").name()).isEqualTo("repository");
    }
}
