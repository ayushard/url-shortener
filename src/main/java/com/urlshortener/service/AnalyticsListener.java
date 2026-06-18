package com.urlshortener.service;

import com.urlshortener.domain.entity.AnalyticsEvent;
import com.urlshortener.domain.entity.Url;
import com.urlshortener.dto.AnalyticsEventDTO;
import com.urlshortener.repository.AnalyticsEventRepository;
import com.urlshortener.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AnalyticsListener {

    private final AnalyticsEventRepository analyticsRepository;
    private final UrlRepository urlRepository;

    @Async
    @EventListener
    @Transactional
    public void handleAnalyticsEvent(AnalyticsEventDTO eventDTO) {
        Url url = urlRepository.findById(eventDTO.getUrlId()).orElse(null);
        if (url != null) {
            AnalyticsEvent event = AnalyticsEvent.builder()
                    .url(url)
                    .ipAddress(eventDTO.getIpAddress())
                    .userAgent(eventDTO.getUserAgent())
                    .referrer(eventDTO.getReferrer())
                    .build();
            analyticsRepository.save(event);

            url.setClickCount(url.getClickCount() + 1);
            urlRepository.save(url);
        }
    }
}
