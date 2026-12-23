<div align="center">

<img src="docs/banner.svg" alt="Travancore Devaswom Board — Annadanam Meal Coupon Service" width="100%"/>

<br/>

![Java](https://img.shields.io/badge/Java-21%20LTS-FF9933?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.8-7B1E1E?style=for-the-badge&logo=springboot&logoColor=FFE082)
![Database](https://img.shields.io/badge/H2%20%2B%20Flyway-Migrations-D4AF37?style=for-the-badge&logo=flyway&logoColor=3D0814)
![Currency](https://img.shields.io/badge/Currency-INR%20(BigDecimal)-1B4332?style=for-the-badge)
![Timezone](https://img.shields.io/badge/Time%20Zone-IST%20(Asia%2FKolkata)-B45309?style=for-the-badge)

</div>

<p align="center">
  <em>Sacred Annadanam &amp; Prasadam Dining Hall Coupon Pre-Order Service for the Travancore Devaswom Board</em>
</p>

<img src="docs/divider.svg" alt="" width="100%"/>

## 🪔 Sacred Domain & Design Philosophy

Temple dining halls across guest houses and pilgrim centres serve strictly vegetarian (*Sattvic*) meals—such as **Breakfast**, **Veg Lunch Thali**, and **Dinner**—to thousands of devotees every day. Pilgrims pre-order coupons in advance for a chosen date and collect their meals at the designated dining hall.

This service is engineered around four core invariants:

| Pillar | Temple & Engineering Principle | Implementation Choice |
| :--- | :--- | :--- |
| **Paisa-Exact Accounting** | Finance reconciles daily collection down to the single paisa | `BigDecimal` in **INR (₹)** with scale `2` (`RoundingMode.HALF_UP`) and immutable line-item price snapshots |
| **IST Temple Day Discipline** | Temple sevas and daily collections follow Indian Standard Time | Central `Clock` bean pinned to `Asia/Kolkata` (`UTC+05:30`) so `00:15 IST` counts cleanly on that IST calendar date |
| **Zero-Oversell Kitchen Quotas** | Kitchens prepare fixed daily batches under concurrent online + counter demand | Database-backed concurrency control per `(meal_type, meal_date)` |
| **Audit-Grade Schema & Errors** | Clear, predictable contracts for staff, pilgrims, and auditors | Versioned **Flyway** migrations (`ddl-auto: validate`) and a unified `ApiError` JSON response |

<img src="docs/divider.svg" alt="" width="100%"/>

## 🛠️ Tech Stack & Architecture

- **Language:** Java 21
- **Framework:** Spring Boot 3.5.8 (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`)
- **Database & Migrations:** H2 embedded relational database + Flyway (`db/migration`)
- **Testing:** JUnit 5, Spring Boot Test (`MockMvc`), concurrency integration tests

```text
src/main/java/com/tdb/meals/
├── TdbMealsBackendApplication.java
└── common/
    ├── api/
    │   ├── ApiError.java                # Unified JSON error contract
    │   ├── GlobalExceptionHandler.java  # Consistent validation & error handling
    │   └── HealthController.java        # GET /api/v1/health (INR & IST check)
    └── config/
        └── TimeConfig.java              # Central Asia/Kolkata Clock bean
```

<img src="docs/divider.svg" alt="" width="100%"/>

## 🚀 How to Run & Test

### Prerequisites
- **JDK 21** (set `JAVA_HOME` to your JDK 21 installation if another JDK is default on `PATH`)
- Maven Wrapper (`./mvnw` on Linux/macOS or `.\mvnw.cmd` on Windows)

### Run the Application

```powershell
# Windows PowerShell (ensure JDK 21 is active)
$env:JAVA_HOME = "C:\Users\ikm\.jdks\openjdk-21.0.2"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
./mvnw spring-boot:run
```

Verify the running service:

```bash
curl http://localhost:8080/api/v1/health
```

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs
- **H2 Web Console:** http://localhost:8080/h2-console (`jdbc:h2:mem:tdb_meals`, user `sa`, blank password)

### Run the Test Suite & Formatting Checks

```powershell
# Windows PowerShell
.\mvnw.cmd spotless:check test
```

```bash
# Linux / macOS
./mvnw spotless:check test
```

<img src="docs/divider.svg" alt="" width="100%"/>

## 📜 Feature Roadmap & Pull Requests

Each problem is built in its own feature branch, reviewed via line comments, passes Spotless + JaCoCo CI checks, and is merged into `main`:

| Problem | Scope | Branch | Pull Request | Status |
| :---: | :--- | :--- | :--- | :---: |
| **P1** | Meals & Orders API (Vegetarian meal types, server-side INR totals, unified JSON errors, Swagger, Spotless & JaCoCo CI) | `feature/p1-meals` | [PR #1](https://github.com/CarthikYes/tdb-meals-backend/pull/1) | ✅ Merged |
| **P2** | Order Search (Indexed centre/date/status/phone queries + stable pagination + Flyway migrations) | `feature/p2-order-search` | [PR #2](https://github.com/CarthikYes/tdb-meals-backend/pull/2) | ✅ Merged |
| **P3** | Daily Limits (Optional per-meal daily caps safe under concurrent online & counter orders) | `feature/p3-daily-limits` | [PR #3](https://github.com/CarthikYes/tdb-meals-backend/pull/3) | ✅ Merged |
| **P4** | Cancellation & Daily Collection (Free daily limit on cancel + paisa-exact IST daily report) | `feature/p4-cancellation-collection` | [PR #4](https://github.com/CarthikYes/tdb-meals-backend/pull/4) | ✅ Merged |

See [CHANGELOG.md](CHANGELOG.md) for detailed release notes per problem.
