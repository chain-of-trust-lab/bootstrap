package com.github.chainoftrustlab.bootstrap;

import com.github.chainoftrustlab.bootstrap.config.Config;
import com.github.chainoftrustlab.bootstrap.support.Fail;

/// Reads the configuration, runs the bootstrap, and turns a failure into its message and exit code 1.
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try {
            new Bootstrap(Config.read(args, System.in)).run();
        } catch (Fail e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }
}
