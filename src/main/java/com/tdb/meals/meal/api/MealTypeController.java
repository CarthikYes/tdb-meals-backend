package com.tdb.meals.meal.api;

import com.tdb.meals.meal.api.MealTypeDtos.CreateMealTypeRequest;
import com.tdb.meals.meal.api.MealTypeDtos.MealAvailabilityResponse;
import com.tdb.meals.meal.api.MealTypeDtos.MealTypeResponse;
import com.tdb.meals.meal.api.MealTypeDtos.UpdateMealTypeRequest;
import com.tdb.meals.meal.service.MealTypeService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MealTypeController {

    private final MealTypeService mealTypeService;

    public MealTypeController(MealTypeService mealTypeService) {
        this.mealTypeService = mealTypeService;
    }

    @PostMapping("/centres/{centreId}/meal-types")
    @ResponseStatus(HttpStatus.CREATED)
    public MealTypeResponse createMealType(
            @PathVariable Long centreId, @Valid @RequestBody CreateMealTypeRequest request) {
        return mealTypeService.create(centreId, request);
    }

    @GetMapping("/centres/{centreId}/meal-types")
    public List<MealTypeResponse> listMealTypes(
            @PathVariable Long centreId, @RequestParam(defaultValue = "false") boolean activeOnly) {
        return mealTypeService.listByCentre(centreId, activeOnly);
    }

    @GetMapping("/meal-types/{mealTypeId}")
    public MealTypeResponse getMealType(@PathVariable Long mealTypeId) {
        return mealTypeService.getById(mealTypeId);
    }

    @PatchMapping("/meal-types/{mealTypeId}")
    public MealTypeResponse updateMealType(
            @PathVariable Long mealTypeId, @Valid @RequestBody UpdateMealTypeRequest request) {
        return mealTypeService.update(mealTypeId, request);
    }

    @GetMapping("/meal-types/{mealTypeId}/availability")
    public MealAvailabilityResponse getAvailability(
            @PathVariable Long mealTypeId, @RequestParam(required = false) LocalDate date) {
        return mealTypeService.getAvailability(mealTypeId, date);
    }
}
