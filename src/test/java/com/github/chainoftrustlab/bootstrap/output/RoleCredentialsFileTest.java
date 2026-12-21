package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.dto.AnonCredsCredential;
import com.github.chainoftrustlab.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.bootstrap.domain.RoleCredential;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile.Holder;
import com.github.chainoftrustlab.bootstrap.output.RoleCredentialsFile.Issued;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RoleCredentialsFileTest.")
class RoleCredentialsFileTest {
    private static final String ROOT = "output/RoleCredentialsFileTest";

    @TempDir
    private Path outputDir;

    @DisplayName("T1. GIVEN a holder with both credentials, WHEN write, THEN role-credentials.json summarizes them under the target app")
    @Test
    void test1() throws IOException {
        // given
        var target = RoleCredentialsFile.ofOrganizationIn(outputDir);
        var anoncreds = Data.read("%s/anoncreds.json".formatted(ROOT), AnonCredsCredential.class);
        var jsonLd = Data.read("%s/json-ld.json".formatted(ROOT), W3cRecord.class);
        var holder = new Holder("build.verified", new Did("DidBuild"), "c-build", new RoleCredential(anoncreds, jsonLd));
        var issued = new Issued(TargetApp.VERIFIED, new Did("DidO"), "DidO:3:CL:1:role", List.of(holder));

        // when
        target.write(List.of(issued));

        // then
        var actual = Files.readString(outputDir.resolve("role-credentials.json"));
        then(actual).isEqualTo(Data.text("%s/expected.json".formatted(ROOT)));
    }
}
