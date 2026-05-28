package com.example.cams.exception;

import java.time.Instant;
import java.util.List;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors,
        SubmissionGateDetails submissionGate
) {

    public record FieldErrorDetail(String field, String message) {
    }

    public record SubmissionGateDetails(long total, long audited, long pending) {
    }

    public static ApiError simple(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, null, null);
    }
}
