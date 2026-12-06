package com.github.chainoftrustlab.bootstrap.support;

import java.util.ArrayList;
import java.util.List;

/// Collects the fields of a credential that do not say what they should, then fails with all of them at once.
public final class Check {
    private final List<String> problems = new ArrayList<>();

    public Check equal(String field, Object actual, Object expected) {
        if (!actual.equals(expected)) problems.add("%s is %s, expected %s".formatted(field, actual, expected));
        return this;
    }

    public Check present(String field, String actual) {
        if (actual.isEmpty()) problems.add("%s is missing".formatted(field));
        return this;
    }

    public Check startsWith(String field, String actual, String prefix) {
        if (!actual.startsWith(prefix)) problems.add("%s is %s, expected %s...".formatted(field, actual, prefix));
        return this;
    }

    /// fails if any field was wrong: "<what> with unexpected values: <field> is ..., expected ...; ..."
    public void orFail(String what) {
        if (!problems.isEmpty()) {
            throw Fail.ofUnexpectedValues(what, problems);
        }
    }
}
