package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.setup.Actor;
import com.github.chainoftrustlab.bootstrap.setup.Actors;
import com.github.chainoftrustlab.bootstrap.setup.Context;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.TreeMap;

/// The bootstrap's actors and context on the agents of a {@link StubAcaPy}.
public final class Agents {
    private Agents() {}

    public static Actor actor(StubAcaPy acapy, Role role, String did) {
        return new Actor(role, acapy.admin(role.agent()), new Did(did));
    }

    public static Actors actors(Actor... actors) {
        var byRole = new LinkedHashMap<Role, Actor>();
        for (var actor : actors) byRole.put(actor.role(), actor);

        return new Actors(byRole);
    }

    public static Context context(StubAcaPy acapy, Path outputDir, String... agents) {
        return context(acapy, new VirtualTime(), outputDir, agents);
    }

    public static Context context(StubAcaPy acapy, Wait.Time time, Path outputDir, String... agents) {
        var keys = new TreeMap<String, String>();
        for (var agent : agents) keys.put(agent, "key-%s".formatted(agent));

        return Context.of(new Config(acapy.host("ledger"), acapy.domain(), outputDir, keys), time);
    }
}
