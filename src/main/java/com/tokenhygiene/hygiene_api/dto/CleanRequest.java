package com.tokenhygiene.hygiene_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CleanRequest(

        @NotBlank(message = "Input text must not be empty.")
        @Size(max = 100_000, message = "Input text exceeds maximum limit of 100,000 characters.")
        String text,

        @Pattern(
                regexp = "^(?i)(auto|ecommerce|fintech|transcript)$",
                message = "Mode must be one of: auto, ecommerce, fintech, transcript."
        )
        String mode
) {
    public String resolvedMode() {
        return (mode == null || mode.isBlank()) ? "auto" : mode.trim().toLowerCase();
    }
}
