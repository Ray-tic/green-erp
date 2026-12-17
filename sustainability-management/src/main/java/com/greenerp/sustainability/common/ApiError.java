package com.greenerp.sustainability.common;

import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatusCode;

public record ApiError(Instant timestamp, int status, String message, List<Violation> violations) {

    public record Violation(String field, String message) {
    }

    public static ApiError of(HttpStatusCode status, String message, List<Violation> violations) {
        return new ApiError(Instant.now(), status.value(), message, violations);
    }
}
