package com.innopolis.reviewclassifier.integration;

import com.innopolis.reviewclassifier.adapters.inbound.ReviewHttpHandler;
import com.innopolis.reviewclassifier.adapters.outbound.ConsoleQualityClientAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.FileAuditLoggerAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.FileSentimentModelAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.RegexPIISanitizerAdapter;
import com.innopolis.reviewclassifier.application.ClassifyReviewUseCase;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;

import static com.innopolis.reviewclassifier.TestAssertions.assertEquals;
import static com.innopolis.reviewclassifier.TestAssertions.assertFalse;
import static com.innopolis.reviewclassifier.TestAssertions.assertTrue;

public class ReviewApiIntegrationTest {

    public static void runAll() throws Exception {
        Path tempDir = Files.createTempDirectory("review-classifier-it-");
        Path tempLogFile = tempDir.resolve("audit-integration.log");

        FileSentimentModelAdapter modelAdapter = new FileSentimentModelAdapter("non-existent-model.bin");
        RegexPIISanitizerAdapter sanitizerAdapter = new RegexPIISanitizerAdapter();
        ConsoleQualityClientAdapter qualityClientAdapter = new ConsoleQualityClientAdapter();
        FileAuditLoggerAdapter auditLoggerAdapter = new FileAuditLoggerAdapter(tempLogFile.toString());

        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(
                sanitizerAdapter,
                modelAdapter,
                qualityClientAdapter,
                auditLoggerAdapter
        );

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/reviews/classify", new ReviewHttpHandler(useCase));
        server.createContext("/health", new ReviewHttpHandler(useCase));
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        int port = server.getAddress().getPort();
        String baseUrl = "http://127.0.0.1:" + port;
        HttpClient client = HttpClient.newHttpClient();

        try {
            testHealthEndpointReturns200(client, baseUrl);
            testClassifyCriticalReviewWithPiiAndVerifyLogFile(client, baseUrl, tempLogFile);
            testClassifyPositiveReviewReturns200(client, baseUrl);
            testEmptyTextReturns400BadRequest(client, baseUrl);
            testUnknownEndpointReturns404(client, baseUrl);
        } finally {
            server.stop(0);
            Files.deleteIfExists(tempLogFile);
            Files.deleteIfExists(tempDir);
        }
    }

    private static void testHealthEndpointReturns200(HttpClient client, String baseUrl) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/health"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, response.statusCode(), "Health endpoint must return HTTP 200");
        assertTrue(response.body().contains("\"status\":\"UP\""), "Health body must contain UP");
    }

    private static void testClassifyCriticalReviewWithPiiAndVerifyLogFile(
            HttpClient client, String baseUrl, Path tempLogFile) throws Exception {
        String payload = "{\"reviewId\":\"it-101\",\"text\":\"Товар ужасный, пришел брак! Иван, +7-999-123-45-67\",\"rating\":1}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v1/reviews/classify"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String body = response.body();

        assertEquals(200, response.statusCode(), "Valid critical request must return HTTP 200");
        assertTrue(body.contains("\"reviewId\":\"it-101\""), "Response must echo reviewId");
        assertTrue(body.contains("\"status\":\"critical\""), "Review with rating 1 and defect keyword must be critical");
        assertTrue(body.contains("\"routedToQuality\":true"), "Critical review must be routed to quality service");

        assertTrue(Files.exists(tempLogFile), "Audit log file must be created on disk");
        String logContent = Files.readString(tempLogFile, StandardCharsets.UTF_8);
        assertFalse(logContent.contains("+7-999-123-45-67"), "Raw phone must not appear in audit log file");
        assertFalse(logContent.contains("Иван"), "Raw name must not appear in audit log file");
        assertTrue(logContent.contains("[PHONE]"), "Audit log must contain [PHONE] placeholder");
    }

    private static void testClassifyPositiveReviewReturns200(HttpClient client, String baseUrl) throws Exception {
        String payload = "{\"reviewId\":\"it-102\",\"text\":\"Отличный товар, доставили быстро!\",\"rating\":5}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v1/reviews/classify"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String body = response.body();

        assertEquals(200, response.statusCode(), "Positive review must return HTTP 200");
        assertTrue(body.contains("\"status\":\"positive\""), "Status must be positive");
        assertTrue(body.contains("\"routedToQuality\":false"), "Positive review must not be routed to quality");
    }

    private static void testEmptyTextReturns400BadRequest(HttpClient client, String baseUrl) throws Exception {
        String invalidPayload = "{\"reviewId\":\"it-103\",\"text\":\"   \",\"rating\":3}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v1/reviews/classify"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(invalidPayload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, response.statusCode(), "Blank review text must return HTTP 400");
        assertTrue(response.body().contains("\"error\""), "Error response must contain error field");
    }

    private static void testUnknownEndpointReturns404(HttpClient client, String baseUrl) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v1/unknown"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, response.statusCode(), "Unknown path must return HTTP 404");
    }
}
