package com.github.chainoftrustlab.bootstrap.testing;

import com.github.chainoftrustlab.acapy.Did;
import com.github.chainoftrustlab.acapy.support.Wait;
import com.github.chainoftrustlab.acapy.testing.StubAcaPy;
import com.github.chainoftrustlab.acapy.testing.VirtualTime;
import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.domain.Role;
import com.github.chainoftrustlab.bootstrap.domain.TargetApp;
import com.github.chainoftrustlab.bootstrap.setup.Actor;
import com.github.chainoftrustlab.bootstrap.setup.Context;
import com.github.chainoftrustlab.bootstrap.setup.TargetAppActors;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.TreeMap;

/// The bootstrap's actors and context on the agents of a {@link StubAcaPy}. The stub tells agents apart by the first
/// label of their host, so `build.verified` and `build.peer` answer what the test scripts for `build`.
public final class Agents {
    public static final TargetApp VERIFIED = TargetApp.VERIFIED;

    private Agents() {}

    public static Actor actor(StubAcaPy acapy, Role role, String did) {
        return new Actor(role, acapy.admin(role.agent()), new Did(did));
    }

    /// the target app's agent for the role, named as in production, such as `build.verified`
    public static Actor actor(StubAcaPy acapy, TargetApp targetApp, Role role, String did) {
        return new Actor(role, acapy.admin(targetApp.agent(role)), new Did(did));
    }

    public static TargetAppActors targetApp(TargetApp targetApp, Actor custodian, Actor... actors) {
        var byRole = new LinkedHashMap<Role, Actor>();
        for (var actor : actors) byRole.put(actor.role(), actor);

        return new TargetAppActors(targetApp, custodian, byRole);
    }

    /// the organization and every agent of every target app, each with the key `key-<name>`
    public static Context context(StubAcaPy acapy, Path outputDir) {
        return context(acapy, new VirtualTime(), outputDir);
    }

    public static Context context(StubAcaPy acapy, Wait.Time time, Path outputDir) {
        var keys = new TreeMap<String, String>();
        keys.put("organization", "key-organization");
        for (var targetApp : TargetApp.values()) {
            for (var role : TargetAppActors.ROLES) keys.put(targetApp.agent(role), "key-%s".formatted(targetApp.agent(role)));
        }

        return Context.of(new Config(acapy.host("ledger"), acapy.domain(), outputDir, keys), time);
    }
}
