package com.github.chainoftrustlab.bootstrap.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ActorType {
    HUMAN("Human"),
    SERVICE("Service");

    private final String term;
}
