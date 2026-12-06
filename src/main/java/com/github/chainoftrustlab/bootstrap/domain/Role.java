package com.github.chainoftrustlab.bootstrap.domain;

import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Arrays;

import static com.github.chainoftrustlab.bootstrap.domain.ActorType.PERSON;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.SERVICE;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.STAGE;

/// A role of the chain of trust: the agent that holds it, its AnonCreds name and the JSON-LD type of its holder.
/// The constants are in the order the roles are issued.
public enum Role {
    AUTHORIZED_MAINTAINER("maintainer", "Authorized Maintainer", PERSON),
    RELEASE_APPROVER("approver", "Release Approver", PERSON),
    BUILDER("build", "Builder", STAGE),
    TESTER("test", "Tester", STAGE),
    PUBLISHER("deliver", "Publisher", STAGE),
    DEPLOY_GATE("deploy", "Deploy Gate", SERVICE),
    RELEASE_CUSTODIAN("project", "Release Custodian", SERVICE);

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

    /// the JSON-LD role is the AnonCreds role without spaces, e.g. DeployGate
    public String term() {
        return anoncreds.replace(" ", "");
    }
}
