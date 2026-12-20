package com.tokenhygiene.hygiene_api.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Configuration
public class SecurityConfig implements WebMvcConfigurer {

    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    @Value("${app.security.api-keys:}")
    private String rawApiKeys;

    @Value("${app.security.playground-rpm:15}")
    private int playgroundRequestsPerMinute;

    @Value("${app.security.api-rpm:120}")
    private int apiRequestsPerMinute;

    // In-memory rate-limit buckets (IP or API Key -> Window Counter)
    private final ConcurrentHashMap<String, RateWindow> rateBuckets = new ConcurrentHashMap<>();

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);

        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("POST", "GET", "OPTIONS")
                .allowedHeaders("Content-Type", "X-API-Key")
                .maxAge(3600);
    }

    @Bean
    public FilterRegistrationBean<Filter> securityHardeningFilter() {
        Set<String> validKeys = Arrays.stream(rawApiKeys.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());

        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");

        registration.setFilter((servletRequest, servletResponse, chain) -> {
            HttpServletRequest request = (HttpServletRequest) servletRequest;
            HttpServletResponse response = (HttpServletResponse) servletResponse;

            // 1. Apply strict browser & API security headers on every response
            applySecurityHeaders(response);

            String path = request.getRequestURI();
            String method = request.getMethod();

            // Allow CORS preflight & static frontend assets
            if ("OPTIONS".equalsIgnoreCase(method) || !path.startsWith("/api/")) {
                chain.doFilter(request, response);
                return;
            }

            // Public health check endpoint
            if ("/api/v1/health".equals(path)) {
                chain.doFilter(request, response);
                return;
            }

            String clientIp = extractClientIp(request);

            // 2. Public Website Playground Endpoints (Rate-limited by IP, no login required)
            if (path.startsWith("/api/v1/playground/")) {
                if (!allowRequest("PG:" + clientIp, playgroundRequestsPerMinute)) {
                    writeJsonError(response, HttpStatus.TOO_MANY_REQUESTS,
                            "Rate limit exceeded for free playground. Request an API key for high-volume usage.");
                    return;
                }
                chain.doFilter(request, response);
                return;
            }

            // 3. Production Paid API Endpoints (Require valid X-API-Key + Rate Limit)
            if (path.startsWith("/api/v1/")) {
                String providedKey = request.getHeader("X-API-Key");
                if (providedKey == null || providedKey.isBlank() || !isValidKeyConstantTime(providedKey, validKeys)) {
                    writeJsonError(response, HttpStatus.UNAUTHORIZED,
                            "Missing or invalid X-API-Key header.");
                    return;
                }

                String keyFingerprint = Integer.toHexString(providedKey.hashCode());
                if (!allowRequest("API:" + keyFingerprint, apiRequestsPerMinute)) {
                    writeJsonError(response, HttpStatus.TOO_MANY_REQUESTS,
                            "API key rate limit exceeded. Please slow down or upgrade your tier.");
                    return;
                }

                chain.doFilter(request, response);
                return;
            }

            writeJsonError(response, HttpStatus.NOT_FOUND, "Endpoint not found.");
        });

        return registration;
    }

    private void applySecurityHeaders(HttpServletResponse response) {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "geolocation=(), microphone=(), camera=()");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
    }

    private boolean isValidKeyConstantTime(String provided, Set<String> validKeys) {
        byte[] providedBytes = provided.getBytes(StandardCharsets.UTF_8);
        boolean matched = false;
        for (String valid : validKeys) {
            byte[] validBytes = valid.getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(providedBytes, validBytes)) {
                matched = true;
            }
        }
        return matched;
    }

    private boolean allowRequest(String bucketKey, int limitPerMinute) {
        long currentMinute = Instant.now().getEpochSecond() / 60;

        // Prevent memory growth if thousands of unique IPs hit the server
        if (rateBuckets.size() > 10_000) {
            rateBuckets.entrySet().removeIf(entry -> entry.getValue().minuteEpoch < currentMinute);
        }

        RateWindow updated = rateBuckets.compute(bucketKey, (k, existing) -> {
            if (existing == null || existing.minuteEpoch != currentMinute) {
                return new RateWindow(currentMinute, 1);
            }
            return new RateWindow(currentMinute, existing.count + 1);
        });

        return updated.count <= limitPerMinute;
    }

    private String extractClientIp(HttpServletRequest request) {
        // Render / Cloudflare / Nginx forward the real visitor IP in X-Forwarded-For
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void writeJsonError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String safeMsg = message.replace("\"", "'");
        response.getWriter().write("{\"error\":\"" + status.getReasonPhrase() + "\",\"message\":\"" + safeMsg + "\"}");
    }

    private record RateWindow(long minuteEpoch, int count) {}
}
