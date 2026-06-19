package com.urlshortener.service;

import com.urlshortener.domain.entity.Url;
import com.urlshortener.domain.entity.User;
import com.urlshortener.dto.UrlRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UrlService {

    private final UrlRepository urlRepository;
    private final SequenceGeneratorService sequenceGeneratorService;
    private final Base62Encoder base62Encoder;
    private final UserRepository userRepository;
    private final RedirectService redirectService;

    @Transactional
    public UrlResponse createUrl(UrlRequest request, String username) {
        if (request.getCustomAlias() != null && !request.getCustomAlias().isEmpty()) {
            if (urlRepository.existsByCustomAlias(request.getCustomAlias())) {
                throw new IllegalArgumentException("Custom alias is already in use.");
            }
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Url url = Url.builder()
                .longUrl(request.getLongUrl())
                .user(user)
                .customAlias(request.getCustomAlias())
                .expiresAt(request.getExpiresAt())
                .isActive(true)
                .build();

        if (request.getCustomAlias() != null && !request.getCustomAlias().isEmpty()) {
            url.setShortCode(request.getCustomAlias());
        } else {
            long seq = sequenceGeneratorService.generateSequence();
            String shortCode = base62Encoder.encode(seq);
            url.setShortCode(shortCode);
        }

        Url savedUrl = urlRepository.save(url);

        return mapToResponse(savedUrl);
    }

    private UrlResponse mapToResponse(Url url) {
        return UrlResponse.builder()
                .id(url.getId())
                .longUrl(url.getLongUrl())
                .shortCode(url.getShortCode())
                .customAlias(url.getCustomAlias())
                .clickCount(url.getClickCount())
                .isActive(url.getIsActive())
                .expiresAt(url.getExpiresAt())
                .createdAt(url.getCreatedAt())
                .shortUrl("http://localhost:8080/" + url.getShortCode())
                .build();
    }

    @Transactional(readOnly = true)
    public List<UrlResponse> getUserUrls(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return urlRepository.findAllByUserId(user.getId()).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public void deleteUrl(UUID id, String username) {
        Url url = getUrlIfOwned(id, username);
        redirectService.invalidateCache(url.getShortCode());
        urlRepository.delete(url);
    }

    @Transactional
    public UrlResponse updateUrl(UUID id, UrlRequest request, String username) {
        Url url = getUrlIfOwned(id, username);
        String oldShortCode = url.getShortCode();
        
        if (request.getCustomAlias() != null && !request.getCustomAlias().isEmpty() && !request.getCustomAlias().equals(url.getCustomAlias())) {
            if (urlRepository.existsByCustomAlias(request.getCustomAlias())) {
                throw new IllegalArgumentException("Custom alias is already in use.");
            }
            url.setCustomAlias(request.getCustomAlias());
            url.setShortCode(request.getCustomAlias());
        }
        
        if (request.getLongUrl() != null) {
            url.setLongUrl(request.getLongUrl());
        }
        if (request.getExpiresAt() != null) {
            url.setExpiresAt(request.getExpiresAt());
        }
        
        Url savedUrl = urlRepository.save(url);
        redirectService.invalidateCache(oldShortCode);
        redirectService.invalidateCache(savedUrl.getShortCode());
        return mapToResponse(savedUrl);
    }
    
    private Url getUrlIfOwned(UUID id, String username) {
        Url url = urlRepository.findByIdWithUser(id)
                .orElseThrow(() -> new IllegalArgumentException("Url not found"));
        if (!url.getUser().getUsername().equals(username)) {
            throw new IllegalArgumentException("Not authorized to modify this URL");
        }
        return url;
    }
}
