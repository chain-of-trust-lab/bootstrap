package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy.Reply;
import com.github.chainoftrustlab.bootstrap.domain.Role;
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

@DisplayName("UT. ActorsTest.")
class ActorsTest {
    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));
        acapy.on("repository", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidRepository\"}}"));
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN agents with public DIDs, WHEN resolve, THEN each agent as the actor of its role")
    @Test
    void test1() {
        // given
        var context = Agents.context(acapy, outputDir, "repository", "organization");

        // when
        var target = Actors.resolve(context);

        // then
        then(target.byRole()).containsOnlyKeys(Role.ORGANIZATION_ISSUER, Role.RELEASE_CUSTODIAN);
        then(target.issuer().agent()).isSameAs(context.agents().get("organization"));
        then(target.issuer().did()).isEqualTo(new Did("DidO"));
        then(target.custodian().name()).isEqualTo("repository");
        then(target.custodian().did()).isEqualTo(new Did("DidRepository"));
    }

    @DisplayName("T2. GIVEN an agent without a public DID, WHEN resolve, THEN fails")
    @Test
    void test2() {
        // given
        acapy.on("repository", "GET", "/wallet/did/public", Reply.ok("{\"result\": null}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> Actors.resolve(Agents.context(acapy, outputDir, "organization", "repository")));

        // then
        then(actual).hasMessage(Fail.ofNoPublicDid("repository").getMessage());
    }

    @DisplayName("T3. GIVEN a role no configured agent holds, WHEN of, THEN fails")
    @Test
    void test3() {
        // given
        var target = Actors.resolve(Agents.context(acapy, outputDir, "organization"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.of(Role.DEPLOYER));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("deploy").getMessage());
    }
}
