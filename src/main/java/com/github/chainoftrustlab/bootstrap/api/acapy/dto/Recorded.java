package com.github.chainoftrustlab.bootstrap.api.acapy.dto;

import java.util.Optional;
import java.util.stream.Stream;

/// An ACA-Py record with a creation time.
public interface Recorded {
    String createdAt();

    /// the record with the latest created_at; the last one wins a tie
    static <T extends Recorded> Optional<T> newest(Stream<T> records) {
        return records.reduce((a, b) -> b.createdAt().compareTo(a.createdAt()) >= 0 ? b : a);
    }
}
