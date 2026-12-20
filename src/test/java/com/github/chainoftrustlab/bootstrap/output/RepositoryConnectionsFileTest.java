package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.output.RepositoryConnectionsFile.Connection;
import com.github.chainoftrustlab.bootstrap.testing.Data;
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

    @DisplayName("T1. GIVEN the actors' connections, WHEN write, THEN repository-connections.json lists them in order")
    @Test
    void test1() throws IOException {
        // given
        var target = RepositoryConnectionsFile.in(outputDir);
        var connections = List.of(
                new Connection("build", new Did("DidBuild"), "c-build"),
                new Connection("deploy", new Did("DidDeploy"), "c-deploy")
        );

        // when
        target.write(new Did("DidRepository"), connections);

        // then
        var actual = Files.readString(outputDir.resolve("repository-connections.json"));
        then(actual).isEqualTo(Data.text("output/RepositoryConnectionsFileTest/expected.json"));
    }
}
