package com.innopolis.reviewclassifier.adapters.outbound;

import com.innopolis.reviewclassifier.domain.PIISanitizerPort;

import java.util.regex.Pattern;

public class RegexPIISanitizerAdapter implements PIISanitizerPort {
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(\\+7|8)[\\s\\-\\(]*\\d{3}[\\s\\-\\)]*\\d{3}[\\s\\-]*\\d{2}[\\s\\-]*\\d{2}"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}"
    );
        private static final Pattern NAME_PATTERN = Pattern.compile(
            "(?<=[,\\s])(Иван|Петр|Пётр|Анна|Мария|Алексей|Дмитрий|Сергей|Елена|Ольга|Наталья|Андрей|Максим|Артём|Артем)(?=[\\s,!\\.\\+]|$)"
    );


    @Override
    public String sanitize(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return "";
        }
        String result = PHONE_PATTERN.matcher(rawText).replaceAll("[PHONE]");
        result = EMAIL_PATTERN.matcher(result).replaceAll("[EMAIL]");
        result = NAME_PATTERN.matcher(result).replaceAll("[NAME]");
        return result;
    }
}
