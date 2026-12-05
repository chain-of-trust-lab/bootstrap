package com.github.chainoftrustlab.bootstrap.support;

/// A failure the operator can act on. Main prints its message, never a stack trace, and exits with 1.
public final class Fail extends RuntimeException {
    public Fail(String message) {
        super(message);
    }
}
