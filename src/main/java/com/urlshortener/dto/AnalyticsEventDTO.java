package com.urlshortener.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.util.UUID;

@Data
@AllArgsConstructor
public class AnalyticsEventDTO {
    private UUID urlId;
    private String ipAddress;
    private String userAgent;
    private String referrer;
}
