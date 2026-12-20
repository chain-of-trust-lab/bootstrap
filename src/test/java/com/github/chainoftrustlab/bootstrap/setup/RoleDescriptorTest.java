package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.dto.PresExRecord;
import com.github.chainoftrustlab.acapy.testing.Data;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. RoleDescriptorTest.")
class RoleDescriptorTest {

    @DisplayName("T1. WHEN of a presentation request")
    @ParameterizedTest(name = "{displayName}. {index}. {0}")
    @MethodSource
    void test1(String name, PresExRecord request, List<RoleDescriptor> expected) {
        // when
        var actual = RoleDescriptor.of(request);

        // then
        then(actual).isEqualTo(expected);
    }

    private static Stream<Arguments> test1() {
        return Stream.of(
                Arguments.of("the organization's and the repository's", record("organization.and.repository.json"), List.of(
                        new RoleDescriptor("organization", "did:sov:DidO"),
                        new RoleDescriptor("repository", "did:sov:DidRepository"))),
                Arguments.of("one that names no issuer", record("role.json"), List.of(new RoleDescriptor("role", ""))),
                Arguments.of("one descriptor of another type", record("other.json"), List.of()),
                Arguments.of("a role and another type", record("role.and.other.json"), List.of()),
                Arguments.of("no request", Data.parse("{}", PresExRecord.class), List.of())
        );
    }

    private static PresExRecord record(String file) {
        return Data.read("setup/RoleDescriptorTest/%s".formatted(file), PresExRecord.class);
    }
}
