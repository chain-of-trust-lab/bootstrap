package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.output.ProjectConnectionsFile.Connection;
import com.github.chainoftrustlab.bootstrap.testing.Data;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. ProjectConnectionsFileTest.")
class ProjectConnectionsFileTest {
    @TempDir
    private Path outputDir;

    @DisplayName("T1. GIVEN the issuing agents' connections, WHEN write, THEN project-connections.json lists them in order")
    @Test
    void test1() throws IOException {
        // given
        var target = ProjectConnectionsFile.in(outputDir);
        var connections = List.of(
                new Connection("build", new Did("DidBuild"), "c-build"),
                new Connection("deploy", new Did("DidDeploy"), "c-deploy")
        );

        // when
        target.write(new Did("DidProject"), connections);

        // then
        var actual = Files.readString(outputDir.resolve("project-connections.json"));
        then(actual).isEqualTo(Data.text("output/ProjectConnectionsFileTest/expected.json"));
    }
}
