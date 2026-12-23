package com.tdb.meals.centre.service;

import com.tdb.meals.centre.api.CentreDtos.CentreResponse;
import com.tdb.meals.centre.api.CentreDtos.CreateCentreRequest;
import com.tdb.meals.centre.domain.Centre;
import com.tdb.meals.centre.domain.CentreRepository;
import com.tdb.meals.common.exception.ConflictException;
import com.tdb.meals.common.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages pilgrim centres operating TDB dining halls.
 */
@Slf4j
@Service
public class CentreService {

    private final CentreRepository centreRepository;
    private final Clock clock;

    public CentreService(CentreRepository centreRepository, Clock clock) {
        this.centreRepository = centreRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CentreResponse> listAll() {
        return centreRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(CentreResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CentreResponse getById(Long centreId) {
        return CentreResponse.from(findEntityById(centreId));
    }

    @Transactional
    public CentreResponse create(CreateCentreRequest request) {
        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
        if (centreRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("Centre with code '" + normalizedCode + "' already exists");
        }

        Centre saved = centreRepository.save(new Centre(
                normalizedCode,
                request.name().trim(),
                request.location().trim(),
                Instant.now(clock)
        ));
        log.info("Created pilgrim centre id={} code={} name={}", saved.getId(), saved.getCode(), saved.getName());
        return CentreResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Centre findEntityById(Long centreId) {
        return centreRepository.findById(centreId)
                .orElseThrow(() -> new ResourceNotFoundException("Centre not found with id: " + centreId));
    }
}
