package com.urlshortener.controller;

import com.urlshortener.dto.UrlRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.service.UrlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/urls")
@RequiredArgsConstructor
public class UrlController {

    private final UrlService urlService;

    @PostMapping
    public ResponseEntity<UrlResponse> createUrl(@Valid @RequestBody UrlRequest request, @AuthenticationPrincipal UserDetails userDetails) {
        UrlResponse response = urlService.createUrl(request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
    
    @GetMapping
    public ResponseEntity<List<UrlResponse>> getUserUrls(@AuthenticationPrincipal UserDetails userDetails) {
        List<UrlResponse> responses = urlService.getUserUrls(userDetails.getUsername());
        return ResponseEntity.ok(responses);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUrl(@PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        urlService.deleteUrl(id, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<UrlResponse> updateUrl(@PathVariable UUID id, @Valid @RequestBody UrlRequest request, @AuthenticationPrincipal UserDetails userDetails) {
        UrlResponse response = urlService.updateUrl(id, request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
}
