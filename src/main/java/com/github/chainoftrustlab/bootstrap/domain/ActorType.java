package com.github.chainoftrustlab.bootstrap.domain;

public enum ActorType {
    HUMAN("Human"),
    SERVICE("Service");

    private final String term;

    ActorType(String term) {
        this.term = term;
    }

    public String term() {
        return term;
    }
}
