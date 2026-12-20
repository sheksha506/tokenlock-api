package com.tokenhygiene.hygiene_api.controller;

import com.tokenhygiene.hygiene_api.dto.CleanRequest;
import com.tokenhygiene.hygiene_api.dto.CleanResponse;
import com.tokenhygiene.hygiene_api.service.HygieneService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HygieneController {

    private final HygieneService hygieneService;

    public HygieneController(HygieneService hygieneService) {
        this.hygieneService = hygieneService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "engine", "java-21-deterministic"));
    }

    // Public Website Playground (No API key needed; rate-limited per IP)
    @PostMapping("/playground/clean")
    public ResponseEntity<CleanResponse> playgroundCleanText(@Valid @RequestBody CleanRequest request) {
        return ResponseEntity.ok(hygieneService.processText(request.text(), request.resolvedMode()));
    }

    @PostMapping(value = "/playground/clean-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CleanResponse> playgroundCleanFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "mode", defaultValue = "auto") String mode
    ) throws IOException {
        return ResponseEntity.ok(hygieneService.processFile(file, validateMode(mode)));
    }

    // Paid Customer API (Protected by X-API-Key header)
    @PostMapping("/clean")
    public ResponseEntity<CleanResponse> apiCleanText(@Valid @RequestBody CleanRequest request) {
        return ResponseEntity.ok(hygieneService.processText(request.text(), request.resolvedMode()));
    }

    @PostMapping(value = "/clean-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CleanResponse> apiCleanFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "mode", defaultValue = "auto") String mode
    ) throws IOException {
        return ResponseEntity.ok(hygieneService.processFile(file, validateMode(mode)));
    }

    private String validateMode(String mode) {
        if (mode == null || mode.isBlank()) return "auto";
        String clean = mode.trim().toLowerCase();
        if (!clean.matches("^(auto|ecommerce|fintech|transcript)$")) {
            throw new IllegalArgumentException("Invalid mode. Allowed: auto, ecommerce, fintech, transcript.");
        }
        return clean;
    }
}
