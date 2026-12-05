package com.github.chainoftrustlab.bootstrap.support;

import java.time.Duration;
import java.util.function.BooleanSupplier;

/// How long to wait for something, and how often to check it.
public record Wait(int timeoutSeconds, int intervalSeconds) {
    /// the ledger and the agents after a rebuild
    public static final Wait STARTUP = new Wait(900, 10);
    /// a connection, a credential exchange or a role registration
    public static final Wait EXCHANGE = new Wait(180, 3);
    /// the time the other agent gets to show an existing connection before it is stale
    public static final Wait STALE = new Wait(15, 3);

    /// waits until done, and fails after the timeout
    public void require(String what, BooleanSupplier done) {
        if (!until(what, done)) throw new Fail("timed out after " + timeoutSeconds + "s waiting for " + what);
    }

    /// waits until done: false if it is not done within the timeout
    public boolean until(String what, BooleanSupplier done) {
        var deadline = System.nanoTime() + Duration.ofSeconds(timeoutSeconds).toNanos();
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) return false;
            System.out.println("  waiting for " + what + "...");
            try {
                Thread.sleep(Duration.ofSeconds(intervalSeconds));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new Fail("interrupted");
            }
        }
        return true;
    }
}
