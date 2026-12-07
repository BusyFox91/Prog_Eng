package com.innopolis.reviewclassifier.adapters.outbound;

import com.innopolis.reviewclassifier.domain.ModelPort;
import java.io.File;
import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

public class FileSentimentModelAdapter implements ModelPort {
    private static final Logger LOGGER = Logger.getLogger(FileSentimentModelAdapter.class.getName());
    private final Map<String, Double> weights;

    public FileSentimentModelAdapter(String modelPath) {
        Map<String, Double> loaded = loadFromFile(modelPath);
        if (loaded == null || loaded.isEmpty()) {
            LOGGER.warning("Model file not found or empty at '" + modelPath + "'. Using built-in default weights.");
            loaded = defaultWeights();
        } else {
            LOGGER.info("Loaded sentiment model weights from '" + modelPath + "' (" + loaded.size() + " tokens).");
        }
        this.weights = Collections.unmodifiableMap(loaded);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Double> loadFromFile(String modelPath) {
        if (modelPath == null || modelPath.trim().isEmpty()) {
            return null;
        }
        File file = new File(modelPath);
        if (!file.exists() || !file.isFile()) {
            return null;
        }
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Object obj = ois.readObject();
            if (obj instanceof Map) {
                return (Map<String, Double>) obj;
            }
        } catch (Exception e) {
            LOGGER.warning("Failed to deserialize model file: " + e.getMessage());
        }
        return null;
    }

    private Map<String, Double> defaultWeights() {
        Map<String, Double> map = new HashMap<>();
        map.put("отличный", 1.5);
        map.put("хороший", 1.2);
        map.put("супер", 1.5);
        map.put("быстро", 1.0);
        map.put("нравится", 1.1);
        map.put("ужасный", -2.0);
        map.put("сломался", -2.5);
        map.put("брак", -3.0);
        map.put("плохой", -1.5);
        map.put("доставили", -0.5);
        return map;
    }

    @Override
    public String predict(String sanitizedText) {
        double score = 0.0;
        String normalized = sanitizedText.toLowerCase(Locale.ROOT).replaceAll("[^а-яa-z0-9\s]", " ");
        for (String word : normalized.split("\s+")) {
            Double w = weights.get(word);
            if (w != null) {
                score += w;
            }
        }
        return score >= 0 ? "positive" : "negative";
    }
}
