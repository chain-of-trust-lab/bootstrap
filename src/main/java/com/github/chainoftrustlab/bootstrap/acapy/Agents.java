package com.github.chainoftrustlab.bootstrap.acapy;

import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Collection;
import java.util.SortedMap;
import java.util.TreeMap;

/// The admin APIs of all configured agents, by name.
public final class Agents {
    private final SortedMap<String, AgentAdmin> byName = new TreeMap<>();

    public Agents(String domain, SortedMap<String, String> adminKeys) {
        adminKeys.forEach((name, key) -> byName.put(name, new AgentAdmin(name, domain, key)));
    }

    /// every configured agent, by name
    public Collection<AgentAdmin> all() {
        return byName.values();
    }

    public AgentAdmin get(String name) {
        var agent = byName.get(name);
        if (agent == null) throw new Fail("no '" + name + "' agent in agent_secrets (03.agents/terraform.tfvars)");
        return agent;
    }

    /// the public DID of a configured agent that has one
    public Did publicDid(String name) {
        var did = get(name).publicDid();
        if (did.isEmpty()) throw new Fail(name + " has no public DID");
        return new Did(did);
    }
}
