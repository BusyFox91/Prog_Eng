package com.innopolis.reviewclassifier;

import com.innopolis.reviewclassifier.adapters.inbound.ReviewHttpHandler;
import com.innopolis.reviewclassifier.adapters.outbound.ConsoleQualityClientAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.FileAuditLoggerAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.FileSentimentModelAdapter;
import com.innopolis.reviewclassifier.adapters.outbound.RegexPIISanitizerAdapter;
import com.innopolis.reviewclassifier.application.ClassifyReviewUseCase;
import com.innopolis.reviewclassifier.domain.AuditLoggerPort;
import com.innopolis.reviewclassifier.domain.ModelPort;
import com.innopolis.reviewclassifier.domain.PIISanitizerPort;
import com.innopolis.reviewclassifier.domain.QualityClientPort;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

public class Main {
    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) throws Exception {
        int port = parsePort(System.getenv("SERVER_PORT"), 8080);
        String modelPath = getEnvOrDefault("MODEL_PATH", "models/sentiment_v1.bin");
        String logPath = getEnvOrDefault("AUDIT_LOG_PATH", "logs/reviews.log");

        PIISanitizerPort sanitizer = new RegexPIISanitizerAdapter();
        ModelPort model = new FileSentimentModelAdapter(modelPath);
        QualityClientPort qualityClient = new ConsoleQualityClientAdapter();
        AuditLoggerPort auditLogger = new FileAuditLoggerAdapter(logPath);

        ClassifyReviewUseCase useCase = new ClassifyReviewUseCase(
                sanitizer, model, qualityClient, auditLogger
        );

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new ReviewHttpHandler(useCase));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        LOGGER.info("ReviewClassifier HTTP server started on port " + port);
        LOGGER.info("Endpoints: POST http://localhost:" + port + "/api/v1/reviews/classify | GET http://localhost:" + port + "/health");
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String val = System.getenv(key);
        return (val != null && !val.trim().isEmpty()) ? val.trim() : defaultValue;
    }

    private static int parsePort(String val, int defaultPort) {
        if (val == null || val.trim().isEmpty()) {
            return defaultPort;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return defaultPort;
        }
    }
}
