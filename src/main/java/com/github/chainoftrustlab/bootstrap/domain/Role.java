package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Arrays;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.domain.ActorType.HUMAN;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.SERVICE;

public enum Role {
    ORGANIZATION_ISSUER("organization", "Organization Issuer", SERVICE),
    AUTHORIZED_MAINTAINER("maintainer", "Authorized Maintainer", HUMAN),
    GATEKEEPER("gatekeeper", "Gatekeeper", HUMAN),
    BUILDER("build", "Builder", SERVICE),
    TESTER("test", "Tester", SERVICE),
    PUBLISHER("publish", "Publisher", SERVICE),
    DEPLOYER("deploy", "Deployer", SERVICE),
    RELEASE_CUSTODIAN("repository", "Release Custodian", SERVICE);

    public static final List<Role> ACTORS = List.of(
            AUTHORIZED_MAINTAINER,
            GATEKEEPER,
            BUILDER,
            TESTER,
            PUBLISHER,
            DEPLOYER
    );

    private final String agent;
    private final String anoncreds;
    private final ActorType actorType;

    Role(String agent, String anoncreds, ActorType actorType) {
        this.agent = agent;
        this.anoncreds = anoncreds;
        this.actorType = actorType;
    }

    public static Role of(String agent) {
        return Arrays.stream(values())
                .filter(role -> role.agent.equals(agent))
                .findFirst()
                .orElseThrow(() -> Fail.ofNoRoleForAgent(agent));
    }

    public String agent() {
        return agent;
    }

    public String anoncreds() {
        return anoncreds;
    }

    public ActorType actorType() {
        return actorType;
    }

    public String term() {
        return anoncreds.replace(" ", "");
    }
}
