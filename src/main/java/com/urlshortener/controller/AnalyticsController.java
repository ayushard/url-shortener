package com.urlshortener.controller;

import com.urlshortener.dto.AnalyticsSummary;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/{urlId}")
    public ResponseEntity<AnalyticsSummary> getAnalytics(@PathVariable UUID urlId, @AuthenticationPrincipal UserDetails userDetails) {
        AnalyticsSummary summary = analyticsService.getSummary(urlId, userDetails.getUsername());
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/top")
    public ResponseEntity<List<UrlResponse>> getTopUrls() {
        return ResponseEntity.ok(analyticsService.getTopUrls());
    }
}
