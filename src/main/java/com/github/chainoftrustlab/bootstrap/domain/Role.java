package com.github.chainoftrustlab.bootstrap.domain;

import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static com.github.chainoftrustlab.bootstrap.domain.ActorType.HUMAN;
import static com.github.chainoftrustlab.bootstrap.domain.ActorType.SERVICE;

@Getter
@RequiredArgsConstructor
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
    private final String title;
    private final ActorType actorType;

    public String titleAsJsonLd() {
        return title.replace(" ", "");
    }
}
