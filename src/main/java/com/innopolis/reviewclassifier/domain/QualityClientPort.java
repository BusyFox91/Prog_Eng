package com.innopolis.reviewclassifier.domain;

public interface QualityClientPort {
    void sendCriticalTicket(String reviewId, String sanitizedText, Integer rating);
}
