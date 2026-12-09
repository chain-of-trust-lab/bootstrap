package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Arrays;
import java.util.List;

import static com.github.chainoftrustlab.bootstrap.domain.ActorType.PERSON;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.SERVICE;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.STAGE;

public enum Role {
    ORGANIZATION_ISSUER("organization", "Organization Issuer", SERVICE),
    AUTHORIZED_MAINTAINER("maintainer", "Authorized Maintainer", PERSON),
    RELEASE_APPROVER("approver", "Release Approver", PERSON),
    BUILDER("build", "Builder", STAGE),
    TESTER("test", "Tester", STAGE),
    PUBLISHER("deliver", "Publisher", STAGE),
    DEPLOY_GATE("deploy", "Deploy Gate", SERVICE),
    RELEASE_CUSTODIAN("project", "Release Custodian", SERVICE);

    public static final List<Role> ISSUANCE_ORDER = List.of(
            AUTHORIZED_MAINTAINER,
            RELEASE_APPROVER,
            BUILDER,
            TESTER,
            PUBLISHER,
            DEPLOY_GATE,
            RELEASE_CUSTODIAN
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
