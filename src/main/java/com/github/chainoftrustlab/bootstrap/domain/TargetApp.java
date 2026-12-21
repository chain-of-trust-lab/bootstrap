package com.github.chainoftrustlab.bootstrap.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

@Getter
@RequiredArgsConstructor
@ToString
public enum TargetApp {
    VERIFIED("app-verified", "verified", "https://github.com/chain-of-trust-lab/app-verified"),
    PEER("app-peer", "peer", "https://github.com/chain-of-trust-lab/app-peer");

    private final String app;
    private final String label;
    private final String repository;

    /// the name of the target app's agent for the role, such as `repository.verified`
    public String agent(Role role) {
        return "%s.%s".formatted(role.agent(), label);
    }

}
