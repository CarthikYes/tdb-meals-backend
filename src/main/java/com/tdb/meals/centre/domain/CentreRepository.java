package com.tdb.meals.centre.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CentreRepository extends JpaRepository<Centre, Long> {

    boolean existsByCodeIgnoreCase(String code);

    Optional<Centre> findByCodeIgnoreCase(String code);
}
