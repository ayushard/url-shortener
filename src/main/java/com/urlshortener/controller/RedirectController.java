package com.urlshortener.controller;

import com.urlshortener.dto.AnalyticsEventDTO;
import com.urlshortener.dto.UrlCacheDto;
import com.urlshortener.service.RedirectService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final RedirectService redirectService;
    private final ApplicationEventPublisher eventPublisher;

    @GetMapping("/{shortCode:[a-zA-Z0-9]+}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        try {
            UrlCacheDto dto = redirectService.getUrlForRedirect(shortCode);
            
            // Publish analytics event asynchronously
            AnalyticsEventDTO event = new AnalyticsEventDTO(
                    dto.getId(),
                    request.getRemoteAddr(),
                    request.getHeader(HttpHeaders.USER_AGENT),
                    request.getHeader(HttpHeaders.REFERER)
            );
            eventPublisher.publishEvent(event);

            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(dto.getLongUrl()))
                    .build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.GONE).build();
        }
    }
}
