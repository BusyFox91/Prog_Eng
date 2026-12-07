package com.innopolis.reviewclassifier.adapters.inbound;

import com.innopolis.reviewclassifier.application.ClassifyReviewUseCase;
import com.innopolis.reviewclassifier.domain.ClassificationResult;
import com.innopolis.reviewclassifier.domain.ReviewRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReviewHttpHandler implements HttpHandler {
    private static final Pattern STRING_FIELD_PATTERN = Pattern.compile("\"([a-zA-Z0-9_]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern NUMBER_FIELD_PATTERN = Pattern.compile("\"([a-zA-Z0-9_]+)\"\\s*:\\s*(-?\\d+)");

    private final ClassifyReviewUseCase useCase;

    public ReviewHttpHandler(ClassifyReviewUseCase useCase) {
        this.useCase = useCase;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if ("GET".equalsIgnoreCase(method) && "/health".equals(path)) {
            sendJson(exchange, 200, "{\"status\":\"UP\"}");
            return;
        }

        if (!"POST".equalsIgnoreCase(method) || !"/api/v1/reviews/classify".equals(path)) {
            sendJson(exchange, 404, "{\"error\":\"Not found\"}");
            return;
        }

        handleClassify(exchange);
    }

    private void handleClassify(HttpExchange exchange) throws IOException {
        try {
            String body = readRequestBody(exchange.getRequestBody());
            ReviewRequest request = parseRequest(body);
            ClassificationResult result = useCase.execute(request);

            String responseJson = String.format(
                    "{\"reviewId\":\"%s\",\"status\":\"%s\",\"baseSentiment\":\"%s\",\"routedToQuality\":%b,\"latencyMs\":%d}",
                    escapeJson(result.getReviewId()),
                    escapeJson(result.getStatus()),
                    escapeJson(result.getBaseSentiment()),
                    result.isRoutedToQuality(),
                    result.getLatencyMs()
            );
            sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        } catch (Exception e) {
            sendJson(exchange, 500, "{\"error\":\"Internal server error\"}");
        }
    }

    private String readRequestBody(InputStream is) throws IOException {
        try (ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[1024];
            int bytesRead;
            while ((bytesRead = is.read(chunk)) != -1) {
                buffer.write(chunk, 0, bytesRead);
            }
            return buffer.toString(StandardCharsets.UTF_8);
        }
    }

    private ReviewRequest parseRequest(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Request body is empty");
        }
        String reviewId = extractStringField(json, "reviewId");
        String text = extractStringField(json, "text");
        Integer rating = extractIntField(json, "rating");
        if (rating == null) {
            throw new IllegalArgumentException("Field 'rating' is required and must be an integer");
        }
        return new ReviewRequest(reviewId, text, rating);
    }

    private String extractStringField(String json, String fieldName) {
        Matcher matcher = STRING_FIELD_PATTERN.matcher(json);
        while (matcher.find()) {
            if (fieldName.equals(matcher.group(1))) {
                return matcher.group(2).replace("\\\"", "\"").replace("\\\\", "\\");
            }
        }
        return null;
    }

    private Integer extractIntField(String json, String fieldName) {
        Matcher matcher = NUMBER_FIELD_PATTERN.matcher(json);
        while (matcher.find()) {
            if (fieldName.equals(matcher.group(1))) {
                try {
                    return Integer.parseInt(matcher.group(2));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ");
    }
}
