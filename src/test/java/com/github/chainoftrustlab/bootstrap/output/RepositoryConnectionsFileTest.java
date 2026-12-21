package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile.Connection;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile.Repository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RepositoryConnectionsFileTest.")
class RepositoryConnectionsFileTest {
    @TempDir
    private Path outputDir;

    @DisplayName("T1. GIVEN a target app's connections, WHEN write, THEN repository-connections.json lists them in order under the target app")
    @Test
    void test1() throws IOException {
        // given
        var target = RepositoryConnectionsFile.in(outputDir);
        var connections = List.of(
                new Connection("build.verified", new Did("DidBuild"), "c-build"),
                new Connection("deploy.verified", new Did("DidDeploy"), "c-deploy")
        );
        var repository = new Repository(TargetApp.VERIFIED, "repository.verified", new Did("DidRepository"), connections);

        // when
        target.write(List.of(repository));

        // then
        var actual = Files.readString(outputDir.resolve("repository-connections.json"));
        then(actual).isEqualTo(Data.text("output/RepositoryConnectionsFileTest/expected.json"));
    }
}
