package com.github.chainoftrustlab.bootstrap.support;

import java.util.ArrayList;
import java.util.List;

/// Collects the fields of a credential that do not say what they should, then fails with all of them at once.
public final class Check {
    private final List<String> problems = new ArrayList<>();

    public Check equal(String field, Object actual, Object expected) {
        if (!actual.equals(expected)) problems.add(field + " is " + actual + ", expected " + expected);
        return this;
    }

    public Check present(String field, String actual) {
        if (actual.isEmpty()) problems.add(field + " is missing");
        return this;
    }

    public Check startsWith(String field, String actual, String prefix) {
        if (!actual.startsWith(prefix)) problems.add(field + " is " + actual + ", expected " + prefix + "...");
        return this;
    }

    /// fails if any field was wrong: "<what> with unexpected values: <field> is ..., expected ...; ..."
    public void orFail(String what) {
        if (!problems.isEmpty()) throw new Fail(what + " with unexpected values: " + String.join("; ", problems));
    }
}
