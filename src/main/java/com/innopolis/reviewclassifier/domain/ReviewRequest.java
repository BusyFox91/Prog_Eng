package com.innopolis.reviewclassifier.domain;

public class ReviewRequest {
    private final String reviewId;
    private final String text;
    private final Integer rating;

    public ReviewRequest(String reviewId, String text, Integer rating) {
        this.reviewId = reviewId;
        this.text = text;
        this.rating = rating;
    }

    public String getReviewId() {
        return reviewId;
    }

    public String getText() {
        return text;
    }

    public Integer getRating() {
        return rating;
    }
}
