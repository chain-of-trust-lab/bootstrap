package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;

public record Actor(Role role, AgentAdmin agent, Did did) {
    static Actor resolve(Context context, String name, Role role) {
        var agent = context.agents().get(name);
        if (agent == null) throw Fail.ofUnknownAgent(name);

        var did = agent.wallet().didPublic();
        if (did.isEmpty()) throw Fail.ofNoPublicDid(agent.name());

        return new Actor(role, agent, new Did(did));
    }

    public String name() {
        return agent.name();
    }
}
