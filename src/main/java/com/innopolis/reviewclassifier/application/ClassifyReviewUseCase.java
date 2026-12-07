package com.innopolis.reviewclassifier.application;

import com.innopolis.reviewclassifier.domain.*;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ClassifyReviewUseCase {
    private static final int MAX_TEXT_LENGTH = 5000;
    private static final int CRITICAL_RATING_THRESHOLD = 2;
    private static final List<String> CRITICAL_KEYWORDS = Arrays.asList(
            "брак", "сломал", "не доставили", "обман", "возврат"
    );

    private final PIISanitizerPort sanitizer;
    private final ModelPort model;
    private final QualityClientPort qualityClient;
    private final AuditLoggerPort auditLogger;

    public ClassifyReviewUseCase(
            PIISanitizerPort sanitizer,
            ModelPort model,
            QualityClientPort qualityClient,
            AuditLoggerPort auditLogger) {
        this.sanitizer = sanitizer;
        this.model = model;
        this.qualityClient = qualityClient;
        this.auditLogger = auditLogger;
    }

    public ClassificationResult execute(ReviewRequest request) {
        validate(request);

        long startNs = System.nanoTime();
        String reviewId = request.getReviewId() != null && !request.getReviewId().trim().isEmpty()
                ? request.getReviewId().trim()
                : "unknown";

        String sanitizedText = sanitizer.sanitize(request.getText());
        String baseSentiment;
        String finalStatus;
        boolean routedToQuality = false;

        try {
            baseSentiment = model.predict(sanitizedText);
            if (isCritical(baseSentiment, request.getRating(), sanitizedText)) {
                finalStatus = "critical";
                qualityClient.sendCriticalTicket(reviewId, sanitizedText, request.getRating());
                routedToQuality = true;
            } else {
                finalStatus = baseSentiment;
            }
        } catch (Exception e) {
            baseSentiment = "error";
            finalStatus = "unclassified";
            auditLogger.logError("MODEL_INFERENCE_FAILED", "ReviewId=" + reviewId + ": " + e.getMessage());
        }

        long latencyMs = (System.nanoTime() - startNs) / 1_000_000L;
        auditLogger.logClassification(reviewId, sanitizedText, finalStatus, latencyMs);

        return new ClassificationResult(reviewId, finalStatus, baseSentiment, routedToQuality, latencyMs);
    }

    private void validate(ReviewRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body must not be null");
        }
        String text = request.getText();
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Field 'text' must not be empty");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Field 'text' exceeds maximum length of " + MAX_TEXT_LENGTH);
        }
        Integer rating = request.getRating();
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new IllegalArgumentException("Field 'rating' must be between 1 and 5");
        }
    }

    private boolean isCritical(String baseSentiment, Integer rating, String text) {
        if (!"negative".equalsIgnoreCase(baseSentiment)) {
            return false;
        }
        if (rating != null && rating <= CRITICAL_RATING_THRESHOLD) {
            return true;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String keyword : CRITICAL_KEYWORDS) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
