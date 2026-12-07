package com.innopolis.reviewclassifier.adapters.outbound;

import com.innopolis.reviewclassifier.domain.AuditLoggerPort;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileAuditLoggerAdapter implements AuditLoggerPort {
    private static final Logger LOGGER = Logger.getLogger(FileAuditLoggerAdapter.class.getName());
    private final Path logFilePath;

    public FileAuditLoggerAdapter(String logPath) {
        this.logFilePath = Paths.get(logPath);
        ensureDirectoryExists();
    }

    private void ensureDirectoryExists() {
        try {
            Path parent = logFilePath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not create log directory: " + logFilePath, e);
        }
    }

    @Override
    public synchronized void logClassification(String reviewId, String maskedText, String status, long latencyMs) {
        String jsonLine = String.format(
                "{\"timestamp\":\"%s\",\"level\":\"INFO\",\"reviewId\":\"%s\",\"status\":\"%s\",\"latencyMs\":%d,\"text\":\"%s\"}%n",
                Instant.now().toString(),
                escapeJson(reviewId),
                escapeJson(status),
                latencyMs,
                escapeJson(maskedText)
        );
        writeLine(jsonLine);
    }

    @Override
    public synchronized void logError(String context, String errorMessage) {
        String jsonLine = String.format(
                "{\"timestamp\":\"%s\",\"level\":\"ERROR\",\"context\":\"%s\",\"message\":\"%s\"}%n",
                Instant.now().toString(),
                escapeJson(context),
                escapeJson(errorMessage)
        );
        writeLine(jsonLine);
    }

    private void writeLine(String line) {
        try (BufferedWriter writer = new BufferedWriter(
                new FileWriter(logFilePath.toFile(), StandardCharsets.UTF_8, true))) {
            writer.write(line);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to write audit log to file: " + logFilePath, e);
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
