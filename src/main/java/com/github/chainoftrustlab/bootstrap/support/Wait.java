package com.github.chainoftrustlab.bootstrap.support;

import java.time.Duration;
import java.util.function.BooleanSupplier;

public record Wait(int timeoutSeconds, int intervalSeconds, Time time) {
    public interface Time {
        Time SYSTEM = new Time() {
            @Override
            public long nanoTime() {
                return System.nanoTime();
            }

            @Override
            public void sleep(Duration duration) throws InterruptedException {
                Thread.sleep(duration);
            }
        };

        long nanoTime();

        void sleep(Duration duration) throws InterruptedException;
    }

    public static Wait startup(Time time) {
        return new Wait(900, 10, time);
    }

    public static Wait exchange(Time time) {
        return new Wait(180, 3, time);
    }

    public static Wait stale(Time time) {
        return new Wait(15, 3, time);
    }

    public void require(String what, BooleanSupplier done) {
        if (!until(what, done)) throw Fail.ofTimeout(timeoutSeconds, what);
    }

    public boolean until(String what, BooleanSupplier done) {
        var deadline = time.nanoTime() + Duration.ofSeconds(timeoutSeconds).toNanos();

        while (!done.getAsBoolean()) {
            if (time.nanoTime() > deadline) return false;
            System.out.printf("  waiting for %s...%n", what);

            try {
                time.sleep(Duration.ofSeconds(intervalSeconds));
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
                throw Fail.ofInterrupted();
            }
        }

        return true;
    }
}
