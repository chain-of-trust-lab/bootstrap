package com.github.chainoftrustlab.bootstrap.domain;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/// The agents of the chain of trust and the role each one holds.
public final class Roles {
    /// issues every role credential
    public static final String ISSUER = "organization";
    /// holds the run's provenance credentials; every other holder issues them
    public static final String PROJECT = "project";

    /// holders in the order they are issued
    public static final SequencedMap<String, Role> BY_AGENT = byAgent();

    private Roles() {
    }

    private static SequencedMap<String, Role> byAgent() {
        var roles = new LinkedHashMap<String, Role>();
        roles.put("maintainer", new Role("Authorized Maintainer", "Person"));
        roles.put("approver", new Role("Release Approver", "Person"));
        roles.put("build", new Role("Builder", "Stage"));
        roles.put("test", new Role("Tester", "Stage"));
        roles.put("deliver", new Role("Publisher", "Stage"));
        roles.put("deploy", new Role("Deploy Gate", "Service"));
        roles.put(PROJECT, new Role("Release Custodian", "Service"));
        return roles;
    }
}
