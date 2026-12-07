package com.innopolis.reviewclassifier.domain;

public interface AuditLoggerPort {
    void logClassification(String reviewId, String sanitizedText, String status, long latencyMs);
    void logError(String context, String message);
}
