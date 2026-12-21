package com.github.chainoftrustlab.bootstrap.output;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.testing.Data;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.output.LedgerIdsFile.Repository;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.catchThrowableOfType;
import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. LedgerIdsFileTest.")
class LedgerIdsFileTest {
    @TempDir
    private Path outputDir;

    @DisplayName("T1. GIVEN two target apps, WHEN write, THEN ledger-ids.json groups the repositories by target app, formatted the way jq does")
    @Test
    void test1() throws IOException {
        // given
        var target = LedgerIdsFile.in(outputDir);
        var repositories = List.of(
                new Repository(TargetApp.VERIFIED, new Did("DidRV"), "DidRV:3:CL:1:role"),
                new Repository(TargetApp.PEER, new Did("DidRP"), "DidRP:3:CL:1:role")
        );

        // when
        target.write("ledger.example:9000", new Did("DidO"), "DidO:2:RoleCredential:1.0", "DidO:3:CL:1:role", repositories);

        // then
        var actual = Files.readString(outputDir.resolve("ledger-ids.json"));
        then(actual).isEqualTo(Data.text("output/LedgerIdsFileTest/expected.json"));
    }

    @DisplayName("T2. WHEN previousIssuerDid")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test2(String name, String content, String expected) throws IOException {
        // given
        if (content != null) Files.writeString(outputDir.resolve("ledger-ids.json"), content);
        var target = LedgerIdsFile.in(outputDir);

        // when
        var actual = target.previousIssuerDid();

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test2() {
        return Stream.of(
                Arguments.of("first run: no file", null, ""),
                Arguments.of("a file from a previous run", "{\"issuer_did\": \"DidO\"}", "DidO"),
                Arguments.of("no issuer_did in it", "{}", ""),
                Arguments.of("not JSON", "ledger", "")
        );
    }

    @DisplayName("T3. GIVEN an output directory that does not exist, WHEN write, THEN fails with the file")
    @Test
    void test3() {
        // given
        var missing = outputDir.resolve("missing");
        var target = LedgerIdsFile.in(missing);

        // when
        var actual = catchThrowableOfType(Fail.class, () -> target.write("l", new Did("DidO"), "S1", "D1", List.of()));

        // then
        then(actual).hasMessageStartingWith(Fail.ofWriteFailed(missing.resolve("ledger-ids.json"), "").getMessage());
    }
}
