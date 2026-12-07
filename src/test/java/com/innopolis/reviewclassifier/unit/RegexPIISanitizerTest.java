package com.innopolis.reviewclassifier.unit;

import com.innopolis.reviewclassifier.adapters.outbound.RegexPIISanitizerAdapter;
import com.innopolis.reviewclassifier.domain.PIISanitizerPort;

public class RegexPIISanitizerTest {

    public static void runAll() {
        testMaskRussianPhoneAndName();
        testMaskEmailAddress();
        testEmptyAndNullInput();
        testCleanTextUnchanged();
    }

    // Parametrized-style test cases for PII masking (Arrange-Act-Assert)
    public static void testMaskRussianPhoneAndName() {
        // Arrange
        PIISanitizerPort sanitizer = new RegexPIISanitizerAdapter();
        String[][] cases = {
                {"Товар ужасный! Иван, +7-999-123-45-67", "Товар ужасный! [NAME], [PHONE]"},
                {"Позвоните на 8 (912) 345-67-89 срочно", "Позвоните на [PHONE] срочно"},
                {"Клиент Алексей оставил номер 89001112233", "Клиент [NAME] оставил номер [PHONE]"}
        };

        for (String[] testCase : cases) {
            String rawText = testCase[0];
            String expected = testCase[1];

            // Act
            String actual = sanitizer.sanitize(rawText);

            // Assert
            assertEquals(expected, actual, "PII phone/name masking mismatch for: " + rawText);
        }
    }

    public static void testMaskEmailAddress() {
        // Arrange
        PIISanitizerPort sanitizer = new RegexPIISanitizerAdapter();
        String rawText = "Пишите на ivan.petrov_99@example.com для возврата";

        // Act
        String actual = sanitizer.sanitize(rawText);

        // Assert
        assertEquals("Пишите на [EMAIL] для возврата", actual, "Email masking failed");
    }

    public static void testEmptyAndNullInput() {
        // Arrange
        PIISanitizerPort sanitizer = new RegexPIISanitizerAdapter();

        // Act & Assert
        assertEquals("", sanitizer.sanitize(null), "Null input should return empty string");
        assertEquals("", sanitizer.sanitize(""), "Empty input should return empty string");
    }

    public static void testCleanTextUnchanged() {
        // Arrange
        PIISanitizerPort sanitizer = new RegexPIISanitizerAdapter();
        String cleanText = "доставка вовремя, товар понравился";

        // Act
        String actual = sanitizer.sanitize(cleanText);

        // Assert
        assertEquals(cleanText, actual, "Clean text without PII must remain unchanged");
    }

    private static void assertEquals(String expected, String actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + " | Expected: '" + expected + "', Actual: '" + actual + "'");
        }
    }
}
