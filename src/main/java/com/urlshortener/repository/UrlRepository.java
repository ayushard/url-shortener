package com.urlshortener.repository;

import com.urlshortener.domain.entity.Url;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

@Repository
public interface UrlRepository extends JpaRepository<Url, UUID> {
    Optional<Url> findByShortCode(String shortCode);
    Optional<Url> findByCustomAlias(String customAlias);
    boolean existsByShortCode(String shortCode);
    boolean existsByCustomAlias(String customAlias);
    List<Url> findAllByUserId(UUID userId);
    List<Url> findTop10ByOrderByClickCountDesc();

    @Query("SELECT u FROM Url u LEFT JOIN FETCH u.user WHERE u.id = :id")
    Optional<Url> findByIdWithUser(@Param("id") UUID id);

    @Query("SELECT u FROM Url u LEFT JOIN FETCH u.user WHERE u.shortCode = :shortCode OR u.customAlias = :shortCode")
    Optional<Url> findByShortCodeOrCustomAlias(@Param("shortCode") String shortCode);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Url u SET u.clickCount = u.clickCount + 1 WHERE u.id = :urlId")
    int incrementClickCount(@Param("urlId") UUID urlId);
}
