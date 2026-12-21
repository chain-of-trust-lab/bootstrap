package com.github.chainoftrustlab.bootstrap.setup;

import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.support.Fail;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

/// The agents of one target app: its repository agent, the Release Custodian, and its actors.
public record TargetAppActors(TargetApp targetApp, Actor custodian, SequencedMap<Role, Actor> byRole) {
    /// every role a target app has an agent for: the Release Custodian, then the actors
    public static final List<Role> ROLES = roles();

    public TargetAppActors {
        byRole = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(byRole));
    }

    static TargetAppActors resolve(Context context, TargetApp targetApp) {
        var custodian = Actor.resolve(context, targetApp.agent(Role.RELEASE_CUSTODIAN), Role.RELEASE_CUSTODIAN);
        var byRole = new LinkedHashMap<Role, Actor>();
        for (var role : Role.ACTORS) {
            byRole.put(role, Actor.resolve(context, targetApp.agent(role), role));
        }

        return new TargetAppActors(targetApp, custodian, byRole);
    }

    public Actor of(Role role) {
        var actor = byRole.get(role);
        if (actor == null) throw Fail.ofUnknownAgent(targetApp.agent(role));
        return actor;
    }

    private static List<Role> roles() {
        var roles = new ArrayList<Role>();
        roles.add(Role.RELEASE_CUSTODIAN);
        roles.addAll(Role.ACTORS);
        return List.copyOf(roles);
    }
}
