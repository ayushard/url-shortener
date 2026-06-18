package com.urlshortener.service;

import com.urlshortener.domain.entity.Url;
import com.urlshortener.dto.AnalyticsSummary;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.repository.AnalyticsEventRepository;
import com.urlshortener.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsEventRepository analyticsEventRepository;
    private final UrlRepository urlRepository;

    public AnalyticsSummary getSummary(UUID urlId, String username) {
        Url url = urlRepository.findById(urlId)
                .orElseThrow(() -> new IllegalArgumentException("URL not found"));
        
        if (!url.getUser().getUsername().equals(username)) {
            throw new IllegalArgumentException("Unauthorized access to analytics");
        }

        long totalClicks = url.getClickCount();
        long clicksToday = analyticsEventRepository.countByUrlIdToday(urlId);

        return AnalyticsSummary.builder()
                .totalClicks(totalClicks)
                .clicksToday(clicksToday)
                .build();
    }

    public List<UrlResponse> getTopUrls() {
        return urlRepository.findTop10ByOrderByClickCountDesc().stream()
                .map(url -> UrlResponse.builder()
                        .id(url.getId())
                        .longUrl(url.getLongUrl())
                        .shortCode(url.getShortCode())
                        .customAlias(url.getCustomAlias())
                        .clickCount(url.getClickCount())
                        .isActive(url.getIsActive())
                        .expiresAt(url.getExpiresAt())
                        .createdAt(url.getCreatedAt())
                        .shortUrl("http://localhost:8080/" + url.getShortCode())
                        .build())
                .collect(Collectors.toList());
    }
}
