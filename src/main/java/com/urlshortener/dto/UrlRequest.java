package com.urlshortener.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.URL;
import java.time.LocalDateTime;

@Data
public class UrlRequest {
    @NotBlank
    @URL
    private String longUrl;
    private String customAlias;
    private LocalDateTime expiresAt;
}
