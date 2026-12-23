# Changelog

All notable changes to **TDB Meals Backend** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [0.4.0] - 2026-12-23 (P4 – Cancellation and Daily Collection)

### Added
- **Flyway Migration (`V5__p4_cancellation_and_collection.sql`):** Added `cancelled_at` and `cancellation_reason` columns to `orders`, plus `idx_orders_centre_status_created_at` index for IST daily collection queries.
- **Order Cancellation (`POST /api/v1/orders/{orderId}/cancel`):**
  - Atomically locks the order and its meal types (in ascending `mealTypeId` order), frees `booked_count` in `meal_daily_usage`, marks status `CANCELLED`, and rejects duplicate cancellations with `409 Conflict`.
- **IST Daily Collection Report (`GET /api/v1/centres/{centreId}/reports/daily-collection?date=`):**
  - Converts the IST calendar day (`Asia/Kolkata`, `[00:00 IST, next day 00:00 IST)`) to UTC instants so orders placed at `00:15 IST` are counted on that IST date.
  - Excludes cancelled orders and computes `BigDecimal` paisa-exact meal-type sums and overall total (`totalAmount == sum(mealTypes.totalAmount)`).
- **Documentation & Tests:** Added `P4CancellationAndCollectionIntegrationTest` and linked all 4 PRs in `README.md`.

## [0.3.0] - 2026-12-23 (P3 – Daily Limits)

### Added
- **Flyway Daily Limits Schema (`V4__p3_daily_limits.sql`):** Added optional `daily_limit` column on `meal_types` and `meal_daily_usage` table tracking `booked_count` per `(meal_type_id, meal_date)`.
- **Meal Type Quota Management & Availability:**
  - Added optional `dailyLimit` on create/update meal type endpoints and `clearDailyLimit` support on `PATCH /api/v1/meal-types/{mealTypeId}`.
  - Added `GET /api/v1/meal-types/{mealTypeId}/availability?date=` returning `dailyLimit`, `bookedCount`, and `remaining`.
- **Concurrency-Safe Quota Enforcement (`OrderService`):**
  - Locks `MealType` rows with `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) in ascending `mealTypeId` order to prevent overselling and multi-item deadlocks under simultaneous online/counter requests.
  - Rejects over-limit orders with `409 Conflict` (`ApiError` JSON).
- **Automated Tests:** `P3DailyLimitsIntegrationTest` verifying limit `5` with `4` ordered (`2` rejected, `1` succeeds) and a 20-thread `CountDownLatch` concurrency test where exactly `5` succeed.

## [0.2.0] - 2026-12-23 (P2 – Order Search)

### Added
- **Flyway Composite Indexes (`V3__p2_order_search_indexes.sql`):** Added `idx_orders_centre_date_status_id`, `idx_orders_centre_phone_id`, `idx_orders_centre_status_id`, and `idx_orders_centre_id` to keep centre/date/status/phone queries index-backed at scale.
- **Paginated Centre Order Search (`GET /api/v1/centres/{centreId}/orders`):**
  - Supports optional `date`, `status`, and `phoneNumber` filters with `page` (`>= 0`, default `0`) and `size` (`1..100`, default `20`).
  - Uses deterministic `ORDER BY id DESC` pagination and two-step batch loading (`findWithDetailsByIdIn`) to avoid N+1 queries and in-memory collection pagination.
- **Automated Tests:** `P2OrderSearchIntegrationTest` covering phone search isolation, multi-page stability without repeats/gaps, pagination validation, and H2 `EXPLAIN` index usage verification.

## [0.1.0] - 2026-12-23 (P1 – Meals and Orders API)

### Added
- **Flyway Schema (`V2__p1_meals_and_orders.sql`):** Added `centres`, `meal_types`, `orders`, and `order_items` tables with INR `DECIMAL` columns and pre-seeded Travancore Devaswom Board pilgrim centres (`SABARIMALA`, `PAMBA`, `ETTUMANOOR`, `VAIKOM`).
- **Centres & Vegetarian Meal Types API:**
  - `GET /api/v1/centres`, `GET /api/v1/centres/{centreId}`, `POST /api/v1/centres`
  - `POST /api/v1/centres/{centreId}/meal-types`, `GET /api/v1/centres/{centreId}/meal-types?activeOnly=`, `GET /api/v1/meal-types/{mealTypeId}`, `PATCH /api/v1/meal-types/{mealTypeId}`
- **Orders & Sacred Coupon Code API:**
  - `POST /api/v1/centres/{centreId}/orders` with server-side `BigDecimal` INR total calculation and immutable unit-price snapshots.
  - `GET /api/v1/orders/{orderId}` and `GET /api/v1/orders/coupon/{couponCode}` for dining hall collection lookup.
  - Human-readable `TDB-YYYYMMDD-XXXXXX` coupon generator (`CouponCodeGenerator`).
- **Structured Observability & Unified Errors:**
  - `RequestLoggingFilter` + `logback-spring.xml` attaching `X-Request-Id` / SLF4J `MDC` (`requestId`) and HTTP latency logs in IST.
  - Consistent `ApiError` JSON responses across validation, business rules (`400`), missing resources (`404`), conflicts (`409`), and unexpected errors (`500`).
- **Automated Tests:** `P1MealsAndOrdersIntegrationTest` verifying ₹160.00 calculation (`2 × ₹60 + 1 × ₹40`), inactive meal rejection, price-snapshot isolation, cross-centre/past-date/duplicate-item guards, and `ApiError` consistency.

## [0.0.1] - 2026-12-23 (Base Setup)

### Added
- Spring Boot 3.5.8 (Java 21) base project with Flyway (`V1__baseline.sql`), H2, IST `Clock` (`Asia/Kolkata`), `HealthController` (`/api/v1/health`), and temple-themed `README.md`.
