package com.github.chainoftrustlab.bootstrap.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.BDDAssertions.then;

@DisplayName("UT. TargetAppTest.")
class TargetAppTest {

    @DisplayName("T1. GIVEN PEER, WHEN its names, THEN the label, the repository URL and the agents follow the contract")
    @Test
    void test1() {
        // given
        var target = TargetApp.PEER;

        // when, then
        then(target.app()).isEqualTo("app-peer");
        then(target.label()).isEqualTo("peer");
        then(target.repository()).isEqualTo("https://github.com/chain-of-trust-lab/app-peer");
        then(target.agent(Role.RELEASE_CUSTODIAN)).isEqualTo("repository.peer");
        then(target.agent(Role.AUTHORIZED_MAINTAINER)).isEqualTo("maintainer.peer");
        then(target.agent(Role.BUILDER)).isEqualTo("build.peer");
    }
}
