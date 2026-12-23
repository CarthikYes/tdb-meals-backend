package com.tdb.meals.meal.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MealTypeRepository extends JpaRepository<MealType, Long> {

    List<MealType> findByCentreIdOrderByIdAsc(Long centreId);

    List<MealType> findByCentreIdAndActiveTrueOrderByIdAsc(Long centreId);

    boolean existsByCentreIdAndNameIgnoreCase(Long centreId, String name);

    boolean existsByCentreIdAndNameIgnoreCaseAndIdNot(Long centreId, String name, Long id);
}
