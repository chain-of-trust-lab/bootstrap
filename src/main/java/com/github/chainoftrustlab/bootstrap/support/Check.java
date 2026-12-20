package com.github.chainoftrustlab.bootstrap.support;

import java.util.ArrayList;
import java.util.List;

public final class Check {
    private final List<String> problems = new ArrayList<>();

    public Check equal(String field, Object actual, Object expected) {
        if (!actual.equals(expected)) {
            problems.add("%s is %s, expected %s".formatted(field, quotedWhenEmpty(actual), quotedWhenEmpty(expected)));
        }

        return this;
    }

    private static Object quotedWhenEmpty(Object value) {
        return "".equals(value) ? "\"\"" : value;
    }

    public Check present(String field, String actual) {
        if (actual.isEmpty()) problems.add("%s is missing".formatted(field));
        return this;
    }

    public Check startsWith(String field, String actual, String prefix) {
        if (!actual.startsWith(prefix)) problems.add("%s is %s, expected %s...".formatted(field, actual, prefix));
        return this;
    }

    public void orFail(String what) {
        if (!problems.isEmpty()) {
            throw Fail.ofUnexpectedValues(what, problems);
        }
    }
}
