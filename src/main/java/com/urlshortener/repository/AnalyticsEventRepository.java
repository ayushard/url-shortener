package com.urlshortener.repository;

import com.urlshortener.domain.entity.AnalyticsEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, UUID> {
    long countByUrlId(UUID urlId);
    
    @Query("SELECT COUNT(a) FROM AnalyticsEvent a WHERE a.url.id = :urlId AND a.clickedAt >= CURRENT_DATE")
    long countByUrlIdToday(@org.springframework.data.repository.query.Param("urlId") UUID urlId);
}
