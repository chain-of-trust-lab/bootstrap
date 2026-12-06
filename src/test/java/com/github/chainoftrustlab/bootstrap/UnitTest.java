package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Connection;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.CredExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.Recorded;
import com.github.chainoftrustlab.bootstrap.api.acapy.dto.W3cRecord;
import com.github.chainoftrustlab.bootstrap.api.http.Query;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Check;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import com.github.chainoftrustlab.bootstrap.support.Json;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnitTest {
    static <T> T parse(String json, Class<T> type) throws Exception {
        return Json.MAPPER.readValue(json, type);
    }

    @Test
    void queryEncodesValuesWithPercentTwenty() {
        assertEquals("?a=x%20y&wql=%7B%22k%22%3A1%7D", Query.of("a", "x y", "wql", "{\"k\":1}"));
    }

    @Test
    void checkListsEveryWrongField() {
        var e = assertThrows(Fail.class, () -> new Check()
                .equal("role", "Tester", "Builder")
                .equal("scope", "s", "s")
                .present("issued_at", "")
                .startsWith("proof.verificationMethod", "did:sov:X#1", "did:sov:Y#")
                .orFail("build holds a credential"));
        assertEquals("build holds a credential with unexpected values: role is Tester, expected Builder; "
                + "issued_at is missing; proof.verificationMethod is did:sov:X#1, expected did:sov:Y#...", e.getMessage());
        new Check()
                .equal("role", "Builder", "Builder")
                .orFail("never");
    }

    @Test
    void didMatchesBareAndSov() {
        var did = new Did("Abc");
        assertEquals("did:sov:Abc", did.sov());
        assertTrue(did.matches("Abc") && did.matches("did:sov:Abc"));
        assertFalse(did.matches("did:indy:Abc"));
        assertEquals("Abc", did.toString());
    }

    @Test
    void roleTermDropsSpaces() {
        assertEquals("DeployGate", Role.DEPLOY_GATE.term());
    }

    @Test
    void recordsReadSnakeCaseAndTolerateMissingFields() throws Exception {
        var connection = parse("{\"connection_id\":\"c1\",\"state\":\"completed\",\"their_did\":\"did:sov:X\",\"extra\":1}",
                Connection.class);
        assertEquals("c1", connection.connectionId());
        assertTrue(connection.active() && connection.usable() && connection.isWith(new Did("X")));

        var empty = parse("{}", Connection.class);
        assertEquals("", empty.state());
        assertTrue(empty.usable());
        assertFalse(empty.active());

        var exchange = parse("{\"cred_ex_record\":{\"thread_id\":\"t\",\"by_format\":{\"cred_offer\":{\"indy\":{}}}}}",
                CredExRecord.Result.class).credExRecord();
        assertTrue(exchange.offers("indy"));
        assertFalse(exchange.offers("ld_proof"));
        assertEquals("", parse("{}", CredExRecord.Result.class).credExRecord().state());

        var record = parse("{\"record_id\":\"r\",\"cred_value\":{\"issuer\":{\"id\":\"did:sov:I\"}}}", W3cRecord.class);
        assertEquals("did:sov:I", record.issuerId());
        assertEquals("did:sov:J", parse("{\"cred_value\":{\"issuer\":\"did:sov:J\"}}", W3cRecord.class).issuerId());
    }

    @Test
    void roleDescriptorOnlyForExactlyOneRoleCredential() throws Exception {
        var role = "{\"id\":\"d\",\"schema\":[{\"uri\":\"" + FakeAcaPy.ROLE_TYPE + "\"}]}";
        var other = "{\"id\":\"o\",\"schema\":[{\"uri\":\"https://example.org#Other\"}]}";
        assertEquals(Optional.of("d"), request(role).roleDescriptor());
        assertEquals(Optional.empty(), request(other).roleDescriptor());
        assertEquals(Optional.empty(), request(role + "," + role).roleDescriptor());
        assertEquals(Optional.empty(), parse("{}", PresExRecord.class).roleDescriptor());
        assertEquals("no reason given", parse("{}", PresExRecord.class).rejection());
    }

    private static PresExRecord request(String descriptors) throws Exception {
        return parse("{\"by_format\":{\"pres_request\":{\"dif\":{\"presentation_definition\":{\"input_descriptors\":["
                + descriptors + "]}}}}}", PresExRecord.class);
    }

    @Test
    void newestPicksLatestCreatedAtAndTheLastOnATie() throws Exception {
        var a = parse("{\"connection_id\":\"a\",\"created_at\":\"2\"}", Connection.class);
        var b = parse("{\"connection_id\":\"b\",\"created_at\":\"1\"}", Connection.class);
        var c = parse("{\"connection_id\":\"c\",\"created_at\":\"2\"}", Connection.class);
        assertEquals("c", Recorded.newest(Stream.of(a, b, c))
                .orElseThrow()
                .connectionId());
        assertEquals(Optional.empty(), Recorded.newest(Stream.<Connection>empty()));
    }

    @Test
    void jsonLdValuesCanBeOneItemOrAList() throws Exception {
        assertEquals(List.of("A"), Json.texts(Json.MAPPER.readTree("\"A\"")));
        assertEquals(List.of("A", "B"), Json.texts(Json.MAPPER.readTree("[\"A\",\"B\"]")));
        assertEquals(List.of(), Json.texts(Json.MAPPER.readTree("{}").path("missing")));
    }

    @Test
    void configReadsKeysFromStdinAndNeverShowsThem() {
        var config = Config.read(new String[]{"--ledger-host", "l", "--agents-domain", "d", "--output-dir", "o"},
                stdin("{\"build\":\"secret-1\",\"organization\":\"secret-2\"}"));
        assertEquals(List.of("build", "organization"), List.copyOf(config.adminKeys().keySet()));
        assertFalse(config.toString().contains("secret"), config.toString());

        assertThrows(Fail.class, () -> Config.read(new String[]{"--ledger-host", "l"}, stdin("{}")));
        assertThrows(Fail.class, () -> Config.read(new String[]{"--ledger-host", "l", "--agents-domain", "d",
                "--output-dir", "o", "--extra", "x"}, stdin("{}")));
        var bad = assertThrows(Fail.class, () -> Config.read(
                new String[]{"--ledger-host", "l", "--agents-domain", "d", "--output-dir", "o"}, stdin("not json secret")));
        assertFalse(bad.getMessage().contains("secret"), bad.getMessage());
    }

    private static ByteArrayInputStream stdin(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
