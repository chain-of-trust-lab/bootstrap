package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.api.acapy.admin.AgentAdmin;
import com.github.chainoftrustlab.bootstrap.domain.Did;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

public record Actors(SequencedMap<Role, Actor> byRole) {
    static Actors resolve(Context context) {
        var byRole = new LinkedHashMap<Role, Actor>();

        for (var agent : context.agents().values()) {
            var role = Role.of(agent.name());
            byRole.put(role, new Actor(role, agent, publicDid(agent)));
        }

        return new Actors(Collections.unmodifiableSequencedMap(byRole));
    }

    public Actor of(Role role) {
        var actor = byRole.get(role);
        if (actor == null) throw Fail.ofUnknownAgent(role.agent());
        return actor;
    }

    public Actor issuer() {
        return of(Role.ORGANIZATION_ISSUER);
    }

    public Actor custodian() {
        return of(Role.RELEASE_CUSTODIAN);
    }

    private static Did publicDid(AgentAdmin agent) {
        var did = agent.wallet().didPublic();
        if (did.isEmpty()) throw Fail.ofNoPublicDid(agent.name());
        return new Did(did);
    }
}
