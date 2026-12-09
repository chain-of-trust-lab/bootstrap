package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import java.util.Optional;
import java.util.stream.Stream;

public interface Recorded {
    String createdAt();

    static <T extends Recorded> Optional<T> newest(Stream<T> records) {
        return records.reduce((a, b) -> b.createdAt().compareTo(a.createdAt()) >= 0 ? b : a);
    }
}
