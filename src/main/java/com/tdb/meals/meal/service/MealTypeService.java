package com.tdb.meals.meal.service;

import com.tdb.meals.centre.domain.Centre;
import com.tdb.meals.centre.service.CentreService;
import com.tdb.meals.common.exception.BusinessRuleException;
import com.tdb.meals.common.exception.ConflictException;
import com.tdb.meals.common.exception.ResourceNotFoundException;
import com.tdb.meals.meal.api.MealTypeDtos.CreateMealTypeRequest;
import com.tdb.meals.meal.api.MealTypeDtos.MealAvailabilityResponse;
import com.tdb.meals.meal.api.MealTypeDtos.MealTypeResponse;
import com.tdb.meals.meal.api.MealTypeDtos.UpdateMealTypeRequest;
import com.tdb.meals.meal.domain.MealDailyUsage;
import com.tdb.meals.meal.domain.MealDailyUsageRepository;
import com.tdb.meals.meal.domain.MealType;
import com.tdb.meals.meal.domain.MealTypeRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages strictly vegetarian meal types offered by a pilgrim centre.
 */
@Slf4j
@Service
public class MealTypeService {

    private final MealTypeRepository mealTypeRepository;
    private final MealDailyUsageRepository mealDailyUsageRepository;
    private final CentreService centreService;
    private final Clock clock;

    public MealTypeService(
            MealTypeRepository mealTypeRepository,
            MealDailyUsageRepository mealDailyUsageRepository,
            CentreService centreService,
            Clock clock) {
        this.mealTypeRepository = mealTypeRepository;
        this.mealDailyUsageRepository = mealDailyUsageRepository;
        this.centreService = centreService;
        this.clock = clock;
    }

    @Transactional
    public MealTypeResponse create(Long centreId, CreateMealTypeRequest request) {
        Centre centre = centreService.findEntityById(centreId);
        String trimmedName = request.name().trim();
        if (mealTypeRepository.existsByCentreIdAndNameIgnoreCase(centreId, trimmedName)) {
            throw new ConflictException("Meal type '" + trimmedName + "' already exists for centre " + centreId);
        }

        boolean active = request.active() == null || request.active();
        BigDecimal normalizedPrice = request.price().setScale(2, RoundingMode.UNNECESSARY);
        MealType saved = mealTypeRepository.save(
                new MealType(centre, trimmedName, normalizedPrice, active, request.dailyLimit(), Instant.now(clock)));

        log.info(
                "Created mealType id={} centreId={} name='{}' priceInr={} active={} dailyLimit={}",
                saved.getId(),
                centreId,
                saved.getName(),
                saved.getPriceInr(),
                saved.isActive(),
                saved.getDailyLimit());
        return MealTypeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<MealTypeResponse> listByCentre(Long centreId, boolean activeOnly) {
        centreService.findEntityById(centreId);
        List<MealType> meals = activeOnly
                ? mealTypeRepository.findByCentreIdAndActiveTrueOrderByIdAsc(centreId)
                : mealTypeRepository.findByCentreIdOrderByIdAsc(centreId);
        return meals.stream().map(MealTypeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MealTypeResponse getById(Long mealTypeId) {
        return MealTypeResponse.from(findEntityById(mealTypeId));
    }

    @Transactional
    public MealTypeResponse update(Long mealTypeId, UpdateMealTypeRequest request) {
        MealType mealType = findEntityById(mealTypeId);
        boolean clearLimit = Boolean.TRUE.equals(request.clearDailyLimit());
        if (clearLimit && request.dailyLimit() != null) {
            throw new BusinessRuleException("Cannot specify both dailyLimit and clearDailyLimit=true");
        }
        if (request.name() == null
                && request.price() == null
                && request.active() == null
                && request.dailyLimit() == null
                && !clearLimit) {
            throw new BusinessRuleException(
                    "At least one field (name, price, active, dailyLimit, or clearDailyLimit) must be provided");
        }

        String updatedName = null;
        if (request.name() != null) {
            updatedName = request.name().trim();
            if (updatedName.isEmpty()) {
                throw new BusinessRuleException("Meal name must not be blank");
            }
            Long centreId = mealType.getCentre().getId();
            if (mealTypeRepository.existsByCentreIdAndNameIgnoreCaseAndIdNot(centreId, updatedName, mealTypeId)) {
                throw new ConflictException("Meal type '" + updatedName + "' already exists for centre " + centreId);
            }
        }

        BigDecimal updatedPrice =
                request.price() != null ? request.price().setScale(2, RoundingMode.UNNECESSARY) : null;

        mealType.updateDetails(
                updatedName, updatedPrice, request.active(), request.dailyLimit(), clearLimit, Instant.now(clock));
        log.info(
                "Updated mealType id={} name='{}' priceInr={} active={} dailyLimit={}",
                mealType.getId(),
                mealType.getName(),
                mealType.getPriceInr(),
                mealType.isActive(),
                mealType.getDailyLimit());
        return MealTypeResponse.from(mealType);
    }

    @Transactional(readOnly = true)
    public MealAvailabilityResponse getAvailability(Long mealTypeId, LocalDate date) {
        MealType mealType = findEntityById(mealTypeId);
        LocalDate targetDate = date != null ? date : LocalDate.now(clock);
        int booked = mealDailyUsageRepository
                .findByMealTypeIdAndMealDate(mealTypeId, targetDate)
                .map(MealDailyUsage::getBookedCount)
                .orElse(0);
        Integer remaining = mealType.getDailyLimit() != null ? Math.max(0, mealType.getDailyLimit() - booked) : null;
        return new MealAvailabilityResponse(
                mealType.getId(), mealType.getName(), targetDate, mealType.getDailyLimit(), booked, remaining);
    }

    @Transactional(readOnly = true)
    public MealType findEntityById(Long mealTypeId) {
        return mealTypeRepository
                .findById(mealTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal type not found with id: " + mealTypeId));
    }

    @Transactional
    public MealType findEntityByIdForUpdate(Long mealTypeId) {
        return mealTypeRepository
                .findByIdForUpdate(mealTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal type not found with id: " + mealTypeId));
    }
}
