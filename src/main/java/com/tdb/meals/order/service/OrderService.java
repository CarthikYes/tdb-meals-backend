package com.tdb.meals.order.service;

import com.tdb.meals.centre.domain.Centre;
import com.tdb.meals.centre.service.CentreService;
import com.tdb.meals.common.config.TimeConfig;
import com.tdb.meals.common.exception.BusinessRuleException;
import com.tdb.meals.common.exception.ConflictException;
import com.tdb.meals.common.exception.ResourceNotFoundException;
import com.tdb.meals.meal.domain.MealDailyUsage;
import com.tdb.meals.meal.domain.MealDailyUsageRepository;
import com.tdb.meals.meal.domain.MealType;
import com.tdb.meals.meal.service.MealTypeService;
import com.tdb.meals.order.api.OrderDtos.CancelOrderRequest;
import com.tdb.meals.order.api.OrderDtos.DailyCollectionReportResponse;
import com.tdb.meals.order.api.OrderDtos.MealCollectionSummary;
import com.tdb.meals.order.api.OrderDtos.OrderLineRequest;
import com.tdb.meals.order.api.OrderDtos.OrderResponse;
import com.tdb.meals.order.api.OrderDtos.PagedResponse;
import com.tdb.meals.order.api.OrderDtos.PlaceOrderRequest;
import com.tdb.meals.order.domain.MealOrder;
import com.tdb.meals.order.domain.MealOrderRepository;
import com.tdb.meals.order.domain.MealOrderRepository.MealCollectionRow;
import com.tdb.meals.order.domain.OrderItem;
import com.tdb.meals.order.domain.OrderStatus;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles pilgrim meal coupon pre-orders, enforcing active vegetarian meal checks
 * and server-side INR total computation.
 */
@Slf4j
@Service
public class OrderService {

    private final MealOrderRepository orderRepository;
    private final CentreService centreService;
    private final MealTypeService mealTypeService;
    private final MealDailyUsageRepository mealDailyUsageRepository;
    private final CouponCodeGenerator couponCodeGenerator;
    private final Clock clock;

    public OrderService(
            MealOrderRepository orderRepository,
            CentreService centreService,
            MealTypeService mealTypeService,
            MealDailyUsageRepository mealDailyUsageRepository,
            CouponCodeGenerator couponCodeGenerator,
            Clock clock) {
        this.orderRepository = orderRepository;
        this.centreService = centreService;
        this.mealTypeService = mealTypeService;
        this.mealDailyUsageRepository = mealDailyUsageRepository;
        this.couponCodeGenerator = couponCodeGenerator;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse placeOrder(Long centreId, PlaceOrderRequest request) {
        Centre centre = centreService.findEntityById(centreId);
        LocalDate todayIst = LocalDate.now(clock);
        if (request.mealDate().isBefore(todayIst)) {
            throw new BusinessRuleException("Meal date " + request.mealDate() + " cannot be in the past (IST)");
        }

        String normalizedPhone = normalizePhone(request.phoneNumber());
        Set<Long> seenMealTypeIds = new HashSet<>();
        for (OrderLineRequest line : request.items()) {
            if (!seenMealTypeIds.add(line.mealTypeId())) {
                throw new BusinessRuleException("Duplicate mealTypeId in order: " + line.mealTypeId());
            }
        }

        // Lock MealType rows in ascending ID order to prevent deadlocks across concurrent multi-item orders
        List<OrderLineRequest> sortedLines = request.items().stream()
                .sorted(Comparator.comparing(OrderLineRequest::mealTypeId))
                .toList();

        Map<Long, MealType> lockedMeals = new HashMap<>();
        for (OrderLineRequest line : sortedLines) {
            MealType mealType = mealTypeService.findEntityByIdForUpdate(line.mealTypeId());
            if (!mealType.getCentre().getId().equals(centreId)) {
                throw new BusinessRuleException(
                        "Meal type " + mealType.getId() + " does not belong to centre " + centreId);
            }
            if (!mealType.isActive()) {
                log.warn(
                        "Rejected order for inactive mealType id={} name='{}' centreId={}",
                        mealType.getId(),
                        mealType.getName(),
                        centreId);
                throw new BusinessRuleException(
                        "Meal type '" + mealType.getName() + "' is inactive and cannot be ordered");
            }

            MealDailyUsage usage = mealDailyUsageRepository
                    .findByMealTypeIdAndMealDate(mealType.getId(), request.mealDate())
                    .orElseGet(() -> new MealDailyUsage(mealType, request.mealDate(), 0));

            if (mealType.getDailyLimit() != null
                    && usage.getBookedCount() + line.quantity() > mealType.getDailyLimit()) {
                int remaining = Math.max(0, mealType.getDailyLimit() - usage.getBookedCount());
                log.warn(
                        "Daily limit exceeded for mealType id={} date={} limit={} booked={} requested={}",
                        mealType.getId(),
                        request.mealDate(),
                        mealType.getDailyLimit(),
                        usage.getBookedCount(),
                        line.quantity());
                throw new ConflictException("Daily limit exceeded for '" + mealType.getName() + "' on "
                        + request.mealDate() + ": requested " + line.quantity() + ", remaining " + remaining
                        + " (limit " + mealType.getDailyLimit() + ")");
            }

            usage.incrementBooked(line.quantity());
            mealDailyUsageRepository.save(usage);
            lockedMeals.put(mealType.getId(), mealType);
        }

        List<OrderItem> lineItems = new ArrayList<>();
        BigDecimal grandTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (OrderLineRequest line : request.items()) {
            MealType mealType = lockedMeals.get(line.mealTypeId());
            BigDecimal lineTotal = mealType.getPriceInr()
                    .multiply(BigDecimal.valueOf(line.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            grandTotal = grandTotal.add(lineTotal);
            lineItems.add(
                    new OrderItem(mealType, mealType.getName(), mealType.getPriceInr(), line.quantity(), lineTotal));
        }

        String couponCode = generateUniqueCouponCode(request.mealDate());
        MealOrder order = new MealOrder(
                centre,
                couponCode,
                request.pilgrimName().trim(),
                normalizedPhone,
                request.diningHall().trim(),
                request.mealDate(),
                grandTotal,
                Instant.now(clock));
        lineItems.forEach(order::addItem);

        MealOrder saved = orderRepository.save(order);
        log.info(
                "Placed order id={} coupon={} centreId={} mealDate={} items={} totalInr={}",
                saved.getId(),
                saved.getCouponCode(),
                centreId,
                saved.getMealDate(),
                saved.getItems().size(),
                saved.getTotalAmountInr());

        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long orderId) {
        MealOrder order = orderRepository
                .findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getByCouponCode(String couponCode) {
        MealOrder order = orderRepository
                .findWithDetailsByCouponCodeIgnoreCase(couponCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with coupon code: " + couponCode));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> searchOrders(
            Long centreId, LocalDate date, OrderStatus status, String phoneNumber, int page, int size) {
        centreService.findEntityById(centreId);

        String normalizedPhone =
                (phoneNumber != null && !phoneNumber.isBlank()) ? normalizePhoneForSearch(phoneNumber) : null;

        Specification<MealOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("centre").get("id"), centreId));
            if (date != null) {
                predicates.add(cb.equal(root.get("mealDate"), date));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (normalizedPhone != null) {
                predicates.add(cb.equal(root.get("phoneNumber"), normalizedPhone));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<MealOrder> pageResult = orderRepository.findAll(spec, pageable);

        List<OrderResponse> content = List.of();
        if (!pageResult.isEmpty()) {
            List<Long> orderedIds =
                    pageResult.getContent().stream().map(MealOrder::getId).toList();
            Map<Long, MealOrder> detailedById = orderRepository.findWithDetailsByIdIn(orderedIds).stream()
                    .collect(Collectors.toMap(MealOrder::getId, Function.identity()));
            content = orderedIds.stream()
                    .map(detailedById::get)
                    .map(OrderResponse::from)
                    .toList();
        }

        log.info(
                "Searched orders centreId={} date={} status={} phoneProvided={} page={} size={} returned={} total={}",
                centreId,
                date,
                status,
                normalizedPhone != null,
                page,
                size,
                content.size(),
                pageResult.getTotalElements());

        return new PagedResponse<>(
                content,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages(),
                pageResult.isFirst(),
                pageResult.isLast());
    }

    @Transactional
    public OrderResponse cancelOrder(Long orderId, CancelOrderRequest request) {
        MealOrder order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Order " + orderId + " is already cancelled");
        }

        // Lock MealTypes in ascending ID order matching placeOrder to guarantee deadlock freedom
        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getMealType().getId()))
                .toList();
        for (OrderItem item : sortedItems) {
            Long mealTypeId = item.getMealType().getId();
            mealTypeService.findEntityByIdForUpdate(mealTypeId);
            mealDailyUsageRepository
                    .findByMealTypeIdAndMealDate(mealTypeId, order.getMealDate())
                    .ifPresent(usage -> {
                        usage.decrementBooked(item.getQuantity());
                        mealDailyUsageRepository.save(usage);
                    });
        }

        String reason = (request != null
                        && request.reason() != null
                        && !request.reason().isBlank())
                ? request.reason().trim()
                : null;
        order.cancel(Instant.now(clock), reason);

        log.info(
                "Cancelled order id={} coupon={} centreId={} mealDate={} freedItems={}",
                order.getId(),
                order.getCouponCode(),
                order.getCentre().getId(),
                order.getMealDate(),
                sortedItems.size());

        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public DailyCollectionReportResponse getDailyCollectionReport(Long centreId, LocalDate date) {
        Centre centre = centreService.findEntityById(centreId);
        LocalDate reportDate = date != null ? date : LocalDate.now(clock);

        Instant startInclusive = reportDate.atStartOfDay(TimeConfig.IST_ZONE).toInstant();
        Instant endExclusive =
                reportDate.plusDays(1).atStartOfDay(TimeConfig.IST_ZONE).toInstant();

        long confirmedCount = orderRepository.countByCentreIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                centreId, OrderStatus.CONFIRMED, startInclusive, endExclusive);
        List<MealCollectionRow> rows = orderRepository.summarizeDailyCollection(centreId, startInclusive, endExclusive);

        List<MealCollectionSummary> summaries = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long totalMealCount = 0;

        for (MealCollectionRow row : rows) {
            BigDecimal mealTotal = row.getTotalAmountInr().setScale(2, RoundingMode.HALF_UP);
            long qty = row.getTotalQuantity();
            summaries.add(new MealCollectionSummary(row.getMealTypeId(), row.getMealTypeName(), qty, mealTotal));
            totalAmount = totalAmount.add(mealTotal);
            totalMealCount += qty;
        }

        log.info(
                "Generated daily collection report centreId={} istDate={} confirmedOrders={} totalMeals={} totalInr={}",
                centreId,
                reportDate,
                confirmedCount,
                totalMealCount,
                totalAmount);

        return new DailyCollectionReportResponse(
                centre.getId(),
                centre.getCode(),
                centre.getName(),
                reportDate,
                TimeConfig.IST_ZONE.getId(),
                "INR",
                confirmedCount,
                totalMealCount,
                totalAmount,
                summaries);
    }

    @Transactional
    public OrderResponse cancelOrder(Long orderId, CancelOrderRequest request) {
        MealOrder order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Order " + orderId + " is already cancelled");
        }

        // Lock MealTypes in ascending ID order matching placeOrder to guarantee deadlock freedom
        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getMealType().getId()))
                .toList();
        for (OrderItem item : sortedItems) {
            Long mealTypeId = item.getMealType().getId();
            mealTypeService.findEntityByIdForUpdate(mealTypeId);
            mealDailyUsageRepository
                    .findByMealTypeIdAndMealDate(mealTypeId, order.getMealDate())
                    .ifPresent(usage -> {
                        usage.decrementBooked(item.getQuantity());
                        mealDailyUsageRepository.save(usage);
                    });
        }

        String reason = (request != null
                        && request.reason() != null
                        && !request.reason().isBlank())
                ? request.reason().trim()
                : null;
        order.cancel(Instant.now(clock), reason);

        log.info(
                "Cancelled order id={} coupon={} centreId={} mealDate={} freedItems={}",
                order.getId(),
                order.getCouponCode(),
                order.getCentre().getId(),
                order.getMealDate(),
                sortedItems.size());

        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public DailyCollectionReportResponse getDailyCollectionReport(Long centreId, LocalDate date) {
        Centre centre = centreService.findEntityById(centreId);
        LocalDate reportDate = date != null ? date : LocalDate.now(clock);

        Instant startInclusive = reportDate.atStartOfDay(TimeConfig.IST_ZONE).toInstant();
        Instant endExclusive =
                reportDate.plusDays(1).atStartOfDay(TimeConfig.IST_ZONE).toInstant();

        long confirmedCount = orderRepository.countByCentreIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                centreId, OrderStatus.CONFIRMED, startInclusive, endExclusive);
        List<MealCollectionRow> rows = orderRepository.summarizeDailyCollection(centreId, startInclusive, endExclusive);

        List<MealCollectionSummary> summaries = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long totalMealCount = 0;

        for (MealCollectionRow row : rows) {
            BigDecimal mealTotal = row.getTotalAmountInr().setScale(2, RoundingMode.HALF_UP);
            long qty = row.getTotalQuantity();
            summaries.add(new MealCollectionSummary(row.getMealTypeId(), row.getMealTypeName(), qty, mealTotal));
            totalAmount = totalAmount.add(mealTotal);
            totalMealCount += qty;
        }

        log.info(
                "Generated daily collection report centreId={} istDate={} confirmedOrders={} totalMeals={} totalInr={}",
                centreId,
                reportDate,
                confirmedCount,
                totalMealCount,
                totalAmount);

        return new DailyCollectionReportResponse(
                centre.getId(),
                centre.getCode(),
                centre.getName(),
                reportDate,
                TimeConfig.IST_ZONE.getId(),
                "INR",
                confirmedCount,
                totalMealCount,
                totalAmount,
                summaries);
    }

    private String generateUniqueCouponCode(LocalDate mealDate) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = couponCodeGenerator.generate(mealDate);
            if (!orderRepository.existsByCouponCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique coupon code");
    }

    private static String normalizePhone(String rawPhone) {
        String normalized = rawPhone.trim().replaceAll("[\\s-]+", "");
        if (normalized.length() < 7) {
            throw new BusinessRuleException("Phone number must contain at least 7 digits");
        }
        return normalized;
    }

    private static String normalizePhoneForSearch(String rawPhone) {
        String normalized = rawPhone.trim().replaceAll("[\\s-]+", "");
        if (normalized.isEmpty()) {
            throw new BusinessRuleException("Phone number search filter must contain digits");
        }
        return normalized;
    }
}
