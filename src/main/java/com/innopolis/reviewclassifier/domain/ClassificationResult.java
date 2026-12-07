package com.innopolis.reviewclassifier.domain;

public class ClassificationResult {
    private final String reviewId;
    private final String status;
    private final String baseSentiment;
    private final boolean routedToQuality;
    private final long latencyMs;

    public ClassificationResult(String reviewId, String status, String baseSentiment, boolean routedToQuality, long latencyMs) {
        this.reviewId = reviewId;
        this.status = status;
        this.baseSentiment = baseSentiment;
        this.routedToQuality = routedToQuality;
        this.latencyMs = latencyMs;
    }

    public String getReviewId() {
        return reviewId;
    }

    public String getStatus() {
        return status;
    }

    public String getBaseSentiment() {
        return baseSentiment;
    }

    public boolean isRoutedToQuality() {
        return routedToQuality;
    }

    public long getLatencyMs() {
        return latencyMs;
    }
}
