package com.innopolis.reviewclassifier.unit;

import com.innopolis.reviewclassifier.application.ClassifyReviewUseCase;
import com.innopolis.reviewclassifier.domain.AuditLoggerPort;
import com.innopolis.reviewclassifier.domain.ClassificationResult;
import com.innopolis.reviewclassifier.domain.ModelPort;
import com.innopolis.reviewclassifier.domain.PIISanitizerPort;
import com.innopolis.reviewclassifier.domain.QualityClientPort;
import com.innopolis.reviewclassifier.domain.ReviewRequest;

import java.util.ArrayList;
import java.util.List;

import static com.innopolis.reviewclassifier.TestAssertions.assertEquals;
import static com.innopolis.reviewclassifier.TestAssertions.assertFalse;
import static com.innopolis.reviewclassifier.TestAssertions.assertTrue;

public class ClassifyReviewUseCaseTest {

    static class StubModel implements ModelPort {
        private final String sentiment;
        private final boolean shouldThrow;
        String lastReceivedText;

        StubModel(String sentiment, boolean shouldThrow) {
            this.sentiment = sentiment;
            this.shouldThrow = shouldThrow;
        }

        @Override
        public String predict(String text) {
            this.lastReceivedText = text;
            if (shouldThrow) {
                throw new RuntimeException("Simulated model inference timeout");
            }
            return sentiment;
        }
    }

    static class SpyQualityClient implements QualityClientPort {
        final List<String> sentTickets = new ArrayList<>();

        @Override
        public void sendCriticalTicket(String reviewId, String maskedText, Integer rating) {
            sentTickets.add(reviewId + "|" + rating + "|" + maskedText);
        }
    }

    static class SpyAuditLogger implements AuditLoggerPort {
        final List<String> infoLogs = new ArrayList<>();
        final List<String> errorLogs = new ArrayList<>();

        @Override
        public void logClassification(String reviewId, String maskedText, String status, long latencyMs) {
            infoLogs.add(reviewId + "|" + status + "|" + maskedText);
        }

        @Override
        public void logError(String context, String errorMessage) {
            errorLogs.add(context + "|" + errorMessage);
        }
    }

    public static void runAll() {
        testPositiveReviewDoesNotRouteToQuality();
        testNegativeReviewWithLowRatingBecomesCriticalAndRoutesToQuality();
        testPiiIsSanitizedBeforeModelAndAuditLog();
        testModelFailureFallsBackToUnclassified();
        testInvalidInputThrowsIllegalArgumentException();
    }

    private static void testPositiveReviewDoesNotRouteToQuality() {
        StubModel model = new StubModel("positive", false);
        PIISanitizerPort sanitizer = text -> text;
        SpyQualityClient qualitySpy = new SpyQualityClient();
        SpyAuditLogger loggerSpy = new SpyAuditLogger();
        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(sanitizer, model, qualitySpy, loggerSpy);

        ClassificationResult result = useCase.execute(new ReviewRequest("rev-1", "Отличный сервис!", 5));

        assertEquals("positive", result.getStatus(), "Status should be positive");
        assertFalse(result.isRoutedToQuality(), "Positive review must not be sent to quality service");
        assertEquals(0, qualitySpy.sentTickets.size(), "Quality spy should have 0 calls");
        assertEquals(1, loggerSpy.infoLogs.size(), "Audit log should record 1 event");
    }

    private static void testNegativeReviewWithLowRatingBecomesCriticalAndRoutesToQuality() {
        StubModel model = new StubModel("negative", false);
        PIISanitizerPort sanitizer = text -> text;
        SpyQualityClient qualitySpy = new SpyQualityClient();
        SpyAuditLogger loggerSpy = new SpyAuditLogger();
        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(sanitizer, model, qualitySpy, loggerSpy);

        ClassificationResult result = useCase.execute(new ReviewRequest("rev-2", "Товар сломался, ужасный брак", 1));

        assertEquals("critical", result.getStatus(), "Negative review with rating 1 must become critical");
        assertTrue(result.isRoutedToQuality(), "Critical review must be routed to quality");
        assertEquals(1, qualitySpy.sentTickets.size(), "Quality spy must be called once");
        assertTrue(qualitySpy.sentTickets.get(0).startsWith("rev-2|1|"), "Ticket must contain reviewId and rating");
    }

    private static void testPiiIsSanitizedBeforeModelAndAuditLog() {
        StubModel model = new StubModel("negative", false);
        PIISanitizerPort stubSanitizer = text -> "Товар ужасный! [NAME], [PHONE]";
        SpyQualityClient qualitySpy = new SpyQualityClient();
        SpyAuditLogger loggerSpy = new SpyAuditLogger();
        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(stubSanitizer, model, qualitySpy, loggerSpy);

        useCase.execute(new ReviewRequest("rev-3", "Товар ужасный! Иван, +7-999-123-45-67", 2));

        assertFalse(model.lastReceivedText.contains("+7-999-123-45-67"), "Raw phone must not reach ML model");
        assertTrue(model.lastReceivedText.contains("[PHONE]"), "Model must receive masked text");
        assertFalse(loggerSpy.infoLogs.get(0).contains("+7-999-123-45-67"), "Raw phone must not reach audit logs");
        assertFalse(qualitySpy.sentTickets.get(0).contains("+7-999-123-45-67"), "Raw phone must not reach quality ticket");
    }

    private static void testModelFailureFallsBackToUnclassified() {
        StubModel failingModel = new StubModel("negative", true);
        PIISanitizerPort sanitizer = text -> text;
        SpyQualityClient qualitySpy = new SpyQualityClient();
        SpyAuditLogger loggerSpy = new SpyAuditLogger();
        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(sanitizer, failingModel, qualitySpy, loggerSpy);

        ClassificationResult result = useCase.execute(new ReviewRequest("rev-4", "Непонятный отзыв", 3));

        assertEquals("unclassified", result.getStatus(), "Model failure must fallback to unclassified");
        assertFalse(result.isRoutedToQuality(), "Unclassified review must not route to quality");
        assertEquals(1, loggerSpy.errorLogs.size(), "Error must be logged");
    }

    private static void testInvalidInputThrowsIllegalArgumentException() {
        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(
                text -> text,
                new StubModel("positive", false),
                new SpyQualityClient(),
                new SpyAuditLogger()
        );

        boolean emptyTextFailed = false;
        try {
            useCase.execute(new ReviewRequest("rev-5", "   ", 4));
        } catch (IllegalArgumentException expected) {
            emptyTextFailed = true;
        }
        assertTrue(emptyTextFailed, "Blank text must throw IllegalArgumentException");

        boolean invalidRatingFailed = false;
        try {
            useCase.execute(new ReviewRequest("rev-6", "Нормально", 10));
        } catch (IllegalArgumentException expected) {
            invalidRatingFailed = true;
        }
        assertTrue(invalidRatingFailed, "Rating out of 1..5 range must throw IllegalArgumentException");
    }
}
