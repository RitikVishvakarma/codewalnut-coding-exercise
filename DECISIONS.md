# Engineering Decisions, Benchmark & AI Verification

## 1. Datastore: Initial H2 vs. MongoDB Migration
- **Initial choice & gap:** The initial submission used H2/JPA for zero-setup execution because neither Docker nor `mongod` was installed locally. While functionally equivalent for SQL `LIKE`, it deviated from the Greenfield MongoDB specification (no Mongo query construction, compound indexes, or `explain` plans).
- **Resolution:** Migrated the backend to **Spring Data MongoDB** (`MongoTemplate` + `Product` `@Document`) with `docker-compose.yml` (`mongo:7`) for local runtime and `de.flapdoodle.embed.mongo.spring3x` (`7.0.14`) in `test` scope so `mvn test` executes against a real `mongod` engine in CI and on machines without Docker.

## 2. Literal Prefix Matching & Index Usage
- **Choice:** `SearchQueryValidator.toAnchoredLiteralRegex` trims and lowercases `q` with `Locale.ROOT`, escapes all PCRE metacharacters (`\ ^ $ . | ? * + ( ) [ ] { }`), and prepends `^`.
- **Why not `Pattern.quote`:** `Pattern.quote` wraps input in `\Q...\E`, which breaks if user input itself contains `\E`. Explicit character escaping handles arbitrary input safely.
- **Alternative considered:** Lexicographical range query (`nameKey >= prefix && nameKey < nextPrefix`). Both use B-tree `IXSCAN` on `{active: 1, nameKey: 1, _id: 1}`; anchored case-sensitive `^prefix` is concise and directly index-supported in MongoDB.

## 3. Exact `count` Overhead & Deep-Pagination Trade-Offs
- **Current contract:** `ProductRepository.searchActive` runs `mongoTemplate.count(query, Product.class)` for exact `total` / `totalPages` and `mongoTemplate.find(query.with(sort).with(pageable), Product.class)` for DB-level `skip`/`limit`.
- **Trade-offs:**
  - `count` on large collections still scans index keys up to the matching range; for very large datasets, `estimatedDocumentCount()` (unfiltered) or a capped count (`limit: 10001` shown as `10,000+`) avoids expensive full-range counts.
  - Offset `skip` degrades linearly at deep pages (`O(skip + limit)`). Capping `page <= 1000` in both backend (`SearchQueryValidator`) and frontend (`App.jsx` `MAX_PAGE = 1000`) bounds worst-case offset cost. For unbounded deep scrolling, keyset/cursor pagination using `(nameKey, _id)` seek (`$gt`) is the preferred alternative.

## 4. Benchmark & `explain("executionStats")` Evidence
Measured via `SearchPerformanceBenchmarkTest` against embedded `mongod 7.0.14` on Windows 11 (Temurin OpenJDK 25.0.3, `50,007` seeded documents):
- **Warmup:** 10 sequential broad queries
- **Measured run:** 60 sequential broad searches (`q="item 00"`, `size=20`, rotating pages `0..4`, `total=900`)
- **Latencies:** `p50 = 8.93 ms`, `p95 = 11.97 ms` (target `<= 200 ms`), `max = 13.67 ms`
- **Query plans (`explain("executionStats")`):**
  - Broad prefix query (`q="item 00"`, `limit=20`): `IXSCAN` on `idx_active_nameKey_id`, `totalDocsExamined = 20`, `totalKeysExamined = 20` (no `COLLSCAN`).
  - Category + prefix query (`q="alpha"`, `category=TOOLS`, `limit=20`): `IXSCAN` on `idx_active_category_nameKey_id`, `totalDocsExamined = 3`, `totalKeysExamined = 4`.

## 5. AI Tool Usage & Challenged Proposals
- **Tools used:** Antigravity (Gemini) for scaffolding, refactoring to MongoDB, writing unit/integration/E2E tests, and drafting documentation.
- **Proposals challenged/changed during review:**
  1. **Regex escaping:** Replaced `Pattern.quote` with explicit metacharacter escaping (`toAnchoredLiteralRegex`) so `\E` in user input cannot terminate literal quoting early.
  2. **Seeder idempotency:** Changed `CatalogSeeder` from skipping when `count > 0` to verifying both total count (`50,007`) and all 7 explicit fixtures (`FIX-001`–`FIX-007`), dropping and re-seeding if a partial seed is detected.
  3. **Frontend pagination cap & stale state:** Fixed `Next` remaining enabled at `page=1000` (which caused `400` on `page=1001`) and cleared stale rows on loading/error, backed by Vitest and Playwright regression tests.
