package com.urlshortener.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SequenceGeneratorService {

    private final EntityManager entityManager;

    @Transactional
    public long generateSequence() {
        Number result = (Number) entityManager.createNativeQuery("SELECT nextval('url_short_seq')").getSingleResult();
        return result.longValue();
    }
}
