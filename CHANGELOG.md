# Changelog

All notable changes to **TDB Meals Backend** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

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
