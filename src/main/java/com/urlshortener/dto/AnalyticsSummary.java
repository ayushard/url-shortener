package com.urlshortener.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AnalyticsSummary {
    private long totalClicks;
    private long clicksToday;
}
