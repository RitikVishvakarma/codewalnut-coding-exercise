# SearchHub Product Search

A focused Spring Boot + React product search application built against the SearchHub catalog search specification (search-only scope: authentication and admin visibility controls are intentionally omitted).

## Architecture

- **Backend (`backend/`)**: Spring Boot 3.4.5 (Java 21+) REST API with Spring Data JPA and an embedded H2 database.
  - Indexed `products` table (`(active, name_key, id)` and `(active, category, name_key, id)`).
  - Seeds **50,007** products on startup: the 7 explicit specification fixtures (`FIX-001` through `FIX-007`) plus 50,000 generated `Item` rows (`ITEM-00001` through `ITEM-50000`).
  - Literal prefix matching on normalized `name_key` (escaping SQL `LIKE` wildcards `%`, `_`, and `\`), exact case-sensitive `category` filtering (`TOOLS`, `OFFICE`, `ELECTRONICS`), `active = true` enforcement, deterministic sorting (`nameKey ASC, id ASC`), and database-level pagination (`page` 0–1000, `size` 1–100).
- **Frontend (`frontend/`)**: React 18 + Vite + Bootstrap 5 search UI.
  - Proxies `/api` requests to `http://localhost:8080`.
  - Debounces search input (300 ms), cancels/ignores stale in-flight requests via `AbortController`, resets to page `0` when query or category changes, formats prices in USD, and provides accessible loading, empty, error, and pagination states.

## Prerequisites

- **Java**: JDK 21+ (verified with OpenJDK 25.0.3)
- **Maven**: 3.9+
- **Node.js**: 20+ and npm (verified with Node v24.18.0 / npm 11.16.0)

## Running Locally

### 1. Start the Spring Boot API

```bash
cd backend
mvn spring-boot:run
```

On Windows PowerShell, use `mvn.cmd spring-boot:run` if `mvn` is not resolved directly.

The API will be available at `http://localhost:8080`.

Example request:

```bash
curl "http://localhost:8080/api/products/search?q=alpha&category=TOOLS&page=0&size=2"
```

### 2. Start the React Frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

## Running Tests

### Backend (JUnit 5 + Spring MockMvc)

```bash
cd backend
mvn test
```

Covers query normalization/validation (`SearchQueryValidatorTest`) and full-stack search behavior against the 50,007-row seeded H2 database (`ProductSearchControllerIntegrationTest`), including literal special-character prefixes (`A+B`, `.*`, `%`), inactive-product exclusion, deterministic tie-breaking, pagination bounds, and `400` validation errors.

### Frontend (Vitest + React Testing Library)

```bash
cd frontend
npm test
```

Covers debounced typing, USD price formatting, page reset on category change, pagination controls, and API error display.

## AI Tools & Verification Notes

- **AI tools used**: Antigravity (Gemini) for scaffolding the Spring Boot API, JPA queries/seeder, React + Bootstrap UI, and unit/integration tests.
- **Verification**:
  - Executed `mvn.cmd test` in `backend/`: 12/12 tests passed (6 unit tests, 6 integration tests).
  - Executed `npm test` and `npm run build` in `frontend/`: 3/3 Vitest tests passed and Vite production bundle built cleanly.
