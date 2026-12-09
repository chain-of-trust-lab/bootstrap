package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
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

@DisplayName("UT. ActorsTest.")
class ActorsTest {
    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));
        acapy.on("project", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidProject\"}}"));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN agents with public DIDs, WHEN resolve, THEN each agent as the actor of its role")
    @Test
    void test1() {
        // given
        var context = acapy.context(outputDir, "project", "organization");

        // when
        var target = Actors.resolve(context);

        // then
        then(target.byRole()).containsOnlyKeys(Role.ORGANIZATION_ISSUER, Role.RELEASE_CUSTODIAN);
        then(target.issuer().agent()).isSameAs(context.agents().get("organization"));
        then(target.issuer().did()).isEqualTo(new Did("DidO"));
        then(target.custodian().name()).isEqualTo("project");
        then(target.custodian().did()).isEqualTo(new Did("DidProject"));
    }

    @DisplayName("T2. GIVEN an agent without a public DID, WHEN resolve, THEN fails")
    @Test
    void test2() {
        // given
        acapy.on("project", "GET", "/wallet/did/public", Reply.ok("{\"result\": null}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> Actors.resolve(acapy.context(outputDir, "organization", "project")));

        // then
        then(actual).hasMessage(Fail.ofNoPublicDid("project").getMessage());
    }

    @DisplayName("T3. GIVEN a role no configured agent holds, WHEN of, THEN fails")
    @Test
    void test3() {
        // given
        var target = Actors.resolve(acapy.context(outputDir, "organization"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.of(Role.DEPLOY_GATE));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("deploy").getMessage());
    }
}
