package com.innopolis.reviewclassifier.domain;

public interface ModelPort {
    String predict(String sanitizedText) throws Exception;
}
