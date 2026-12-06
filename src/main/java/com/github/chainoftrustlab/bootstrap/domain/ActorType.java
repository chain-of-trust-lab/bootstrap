package com.github.chainoftrustlab.bootstrap.domain;

/// What kind of actor holds a role: the JSON-LD type of the credential subject.
public enum ActorType {
    PERSON("Person"),
    STAGE("Stage"),
    SERVICE("Service");

    private final String term;

    ActorType(String term) {
        this.term = term;
    }

    public String term() {
        return term;
    }
}
