package com.innopolis.reviewclassifier.adapters.outbound;

import com.innopolis.reviewclassifier.domain.QualityClientPort;
import java.util.logging.Logger;

public class ConsoleQualityClientAdapter implements QualityClientPort {
    private static final Logger LOGGER = Logger.getLogger(ConsoleQualityClientAdapter.class.getName());

    @Override
    public void sendCriticalTicket(String reviewId, String sanitizedText, Integer rating) {
        LOGGER.info(String.format(
                "[QUALITY_SERVICE_DISPATCH] Critical ticket created | reviewId=%s | rating=%d | text=\"%s\"",
                reviewId, rating, sanitizedText
        ));
    }
}
