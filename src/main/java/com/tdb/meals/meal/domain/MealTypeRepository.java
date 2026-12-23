package com.tdb.meals.meal.domain;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealTypeRepository extends JpaRepository<MealType, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MealType m WHERE m.id = :id")
    Optional<MealType> findByIdForUpdate(@Param("id") Long id);

    List<MealType> findByCentreIdOrderByIdAsc(Long centreId);

    List<MealType> findByCentreIdAndActiveTrueOrderByIdAsc(Long centreId);

    boolean existsByCentreIdAndNameIgnoreCase(Long centreId, String name);

    boolean existsByCentreIdAndNameIgnoreCaseAndIdNot(Long centreId, String name, Long id);
}
