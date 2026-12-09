package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;

/// An actor of the chain of trust: the role it holds, the agent that acts for it and the agent's public DID.
public record Actor(Role role, AgentAdmin agent, Did did) {
    public String name() {
        return agent.name();
    }
}
