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

import static com.github.chainoftrustlab.bootstrap.testing.Agents.VERIFIED;
import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. TargetAppActorsTest.")
class TargetAppActorsTest {
    @TempDir
    private Path outputDir;

    private StubAcaPy acapy;

    @BeforeEach
    void setup() {
        acapy = new StubAcaPy();
        acapy.on("organization", "GET", "/wallet/did/public", Reply.ok("{\"result\": {\"did\": \"DidO\"}}"));
        for (var role : TargetAppActors.ROLES) {
            var did = "{\"result\": {\"did\": \"Did%s\"}}".formatted(role.agent());
            acapy.on(role.agent(), "GET", "/wallet/did/public", Reply.ok(did));
        }
    }

    @AfterEach
    void close() {
        acapy.close();
    }

    @DisplayName("T1. GIVEN agents with public DIDs, WHEN resolve, THEN the target app's agents by role")
    @Test
    void test1() {
        // given
        var context = Agents.context(acapy, outputDir);

        // when
        var target = TargetAppActors.resolve(context, VERIFIED);

        // then
        then(target.targetApp()).isEqualTo(VERIFIED);
        then(target.custodian().name()).isEqualTo("repository.verified");
        then(target.custodian().did()).isEqualTo(new Did("Didrepository"));
        then(target.byRole().keySet()).containsExactlyElementsOf(Role.ACTORS);
        then(target.of(Role.BUILDER).name()).isEqualTo("build.verified");
    }

    @DisplayName("T2. GIVEN an agent without a public DID, WHEN resolve, THEN fails")
    @Test
    void test2() {
        // given
        acapy.on("repository", "GET", "/wallet/did/public", Reply.ok("{\"result\": null}"));

        // when
        var actual = catchThrowableOfType(Fail.class, () -> TargetAppActors.resolve(Agents.context(acapy, outputDir), VERIFIED));

        // then
        then(actual).hasMessage(Fail.ofNoPublicDid("repository.verified").getMessage());
    }

    @DisplayName("T3. GIVEN a role no agent of the target app holds, WHEN of, THEN fails naming the agent")
    @Test
    void test3() {
        // given
        var custodian = Agents.actor(acapy, VERIFIED, Role.RELEASE_CUSTODIAN, "DidR");
        var target = Agents.targetApp(VERIFIED, custodian);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.of(Role.DEPLOYER));

        // then
        then(actual).hasMessage(Fail.ofUnknownAgent("deploy.verified").getMessage());
    }
}
