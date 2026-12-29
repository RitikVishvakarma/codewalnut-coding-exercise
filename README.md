# SearchHub Product Search

A focused Spring Boot + React + MongoDB product search application built against the SearchHub catalog search specification (search-only scope: authentication and admin visibility controls are intentionally omitted).

## Architecture

- **Backend (`backend/`)**: Spring Boot 3.4.5 (Java 21+) REST API with Spring Data MongoDB (`MongoTemplate`).
  - Compound indexes on `products`: `{active: 1, nameKey: 1, _id: 1}` and `{active: 1, category: 1, nameKey: 1, _id: 1}`.
  - Seeds **50,007** products on startup: the 7 explicit specification fixtures (`FIX-001`–`FIX-007`) plus 50,000 generated `Item` rows (`ITEM-00001`–`ITEM-50000`), verifying both total count and fixture presence.
  - Literal prefix matching on normalized `nameKey` (anchored PCRE-escaped regex), exact case-sensitive `category` filtering (`TOOLS`, `OFFICE`, `ELECTRONICS`), `active = true` enforcement, deterministic sorting (`nameKey ASC, _id ASC`), and database-level pagination (`page` 0–1000, `size` 1–100).
- **Frontend (`frontend/`)**: React 18 + Vite + Bootstrap 5 search UI.
  - Proxies `/api` requests to `http://localhost:8080`.
  - Debounces search input (300 ms), cancels/ignores stale in-flight requests via `AbortController` + request ID, resets to page `0` when query or category changes, caps pagination at `page=1000`, clears stale rows on loading/error, and formats prices in USD.

See [DECISIONS.md](DECISIONS.md) for datastore trade-offs, benchmark results (`p95 = 11.97 ms`), `explain` plans, and AI verification notes.

## Prerequisites

- **Java**: JDK 21+ (verified with OpenJDK 25.0.3)
- **Maven**: 3.9+
- **Node.js**: 20+ and npm (verified with Node v24.18.0 / npm 11.16.0)
- **MongoDB**: Docker (`docker compose up -d`) or local MongoDB 7+ on `localhost:27017` (not required for `mvn test`, which uses embedded MongoDB 7.0.14)

## Running Locally

### 1. Start MongoDB

```bash
docker compose up -d
```

### 2. Start the Spring Boot API

```bash
cd backend
mvn spring-boot:run
```

On Windows PowerShell, use `mvn.cmd spring-boot:run` if `mvn` is not resolved directly. Override `MONGODB_URI` if using a non-default MongoDB host.

Example request:

```bash
curl "http://localhost:8080/api/products/search?q=alpha&category=TOOLS&page=0&size=2"
```

### 3. Start the React Frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

## Running Tests

### Backend (JUnit 5 + MockMvc + Embedded MongoDB 7.0.14)

```bash
cd backend
mvn test
```

Runs **13 tests**:
- `SearchQueryValidatorTest` (6 unit tests): normalization, `Locale.ROOT`, regex escaping, category parsing, and bounds.
- `ProductSearchControllerIntegrationTest` (6 integration tests): A3–A7 API behavior, 50,007-doc seed count, and `explain("executionStats")` index verification (`IXSCAN`).
- `SearchPerformanceBenchmarkTest` (1 benchmark test): 60 sequential broad searches (`p50 = 8.93 ms`, `p95 = 11.97 ms`, `max = 13.67 ms`).

### Frontend (Vitest + Playwright E2E)

```bash
cd frontend
npm test         # 6 Vitest component/regression tests
npm run build    # Production Vite build
npm run test:e2e # 3 Playwright browser tests (run `npx playwright install chromium` once first)
```
