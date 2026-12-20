package com.tokenhygiene.hygiene_api.dto;

public record CleanResponse(
        String detectedMode,
        String cleanedText,
        int rawTokens,
        int cleanedTokens,
        int tokensSaved,
        double reductionPercent,
        double estimatedUsdSavedPerMillionCalls,
        double estimatedInrSavedPerMillionCalls,
        long processingTimeMs
) {}
