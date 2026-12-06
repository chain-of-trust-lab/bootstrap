package com.github.chainoftrustlab.bootstrap.acapy;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Collection;
import java.util.SortedMap;
import java.util.TreeMap;

/// The admin APIs of all configured agents, by name, and the agents with a part beyond the role they hold.
public final class Agents {
    /// issues every role credential; it holds no role itself
    public static final String ISSUER = "organization";
    /// holds the run's provenance credentials; every other holder issues them
    public static final String PROJECT = Role.RELEASE_CUSTODIAN.agent();

    private final SortedMap<String, AgentAdmin> byName = new TreeMap<>();

    public Agents(String domain, SortedMap<String, String> adminKeys) {
        adminKeys.forEach((name, key) -> byName.put(name, new AgentAdmin(name, domain, key)));
    }

    public Collection<AgentAdmin> all() {
        return byName.values();
    }

    public AgentAdmin get(String name) {
        var agent = byName.get(name);
        if (agent == null) {
            throw Fail.ofUnknownAgent(name);
        }
        return agent;
    }

    public Did publicDid(String name) {
        var did = get(name).publicDid();
        if (did.isEmpty()) throw Fail.ofNoPublicDid(name);
        return new Did(did);
    }
}
