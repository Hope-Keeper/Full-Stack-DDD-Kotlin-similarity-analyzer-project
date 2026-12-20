# Folio — Book Duplicate Resolver

A full-stack catalog workspace for finding likely duplicate books and reviewing them without merging catalog records. React and TypeScript provide a responsive interface; Kotlin, Spring Boot and MongoDB provide shared persistence. The backend demonstrates a framework-free domain, repository ports, optimistic concurrency, scheduled analysis, and JWT-protected endpoints.

The included catalog is fictional. This repository contains its own implementation and Git history.

## Run the complete shared demo

With Docker and Compose installed, run from the repository root:

```bash
export JWT_SECRET="$(openssl rand -hex 32)"
docker compose -f dockers/production/docker-compose.yml up --build -d
```

Open [Folio](http://localhost:8080). The first build downloads dependencies; the application then seeds 18 fictional books, pending pairs, a split vote, and completed decisions when the active catalog is empty. All visitors use the same MongoDB database. Changes survive browser refreshes and container restarts. The database has no published port. Use MongoDB 7 on incompatible kernels as described below.

Switch between Alex, Mira and Jonah to explore the review workflow. These are **public demo personas**, not verified people. Anyone visiting this deliberately open playground can edit the fictional catalog and run analysis. Do not connect it to real company data.

For public HTTPS hosting, a single-container cloud deployment, or a separate frontend, see [Deployment](DEPLOYMENT.md). Nothing in this repository automatically purchases hosting or publishes data.

### Interface scenarios

- Overview: catalog counts, pending/final decisions, recent activity and manual analysis.
- Catalog: create, view, edit, search, sort, paginate and confirm soft deletion. Book details show metadata, revisions and related suggestions.
- Review queue: pending, approved, rejected, outdated and all-history filters; side-by-side records, score explanation, reviewer identities and vote history.
- Review rules: duplicate-vote prevention, split votes with a third reviewer, finalized locks, and stale suggestions after editing/deletion.
- Confirmed matches: current approved relationships; both source records remain separate.
- Matching lab: editable examples showing normalized text, edit distance, weighted similarity and the threshold.
- JSON import with validation and partial-progress reporting; JSON export without credentials. Import creates new books, not a restoration of IDs or reviews.
- Shared workspace: server-backed persistence, automatic refresh every 15 seconds, explicit refresh, error messages, scoped controls and token connection. A personal browser-only copy is optional and clearly labeled.
- Responsive desktop/mobile layout, keyboard-operable dialogs, loading/error/empty states, and safe reset controls restricted to the personal copy.

The activity view reconstructs book updates and votes from stored records. Analysis/deletion events are session-local, not a durable system-wide audit log. UI search is substring search over the fetched catalog; API search remains MongoDB full-text search. The UI refuses datasets exceeding its pagination safety limit rather than silently truncating them.

### Development with hot reload

Requirements: Node.js 24+, Java 21, Maven, Docker. Start the database and backend as below, with `DEMO_ENABLED=true`. In another terminal:

```bash
cd frontend
npm ci
npm run dev
```

Open [localhost:5173](http://localhost:5173). Vite proxies API requests to port 8080 (`API_PROXY_TARGET` overrides it). Live/shared mode is the default. To work without a backend, use `VITE_DEFAULT_MODE=demo npm run dev`; that mode stores only fictional personal data in localStorage.

To package the UI into the executable JAR:

```bash
npm --prefix frontend ci
npm --prefix frontend run build
mvn -s .mvn/settings.xml -Pui -Dmaven.test.skip=false package
export DEMO_ENABLED=true
java -jar bootstrap/target/app.jar
```

`JWT_SECRET` and a running MongoDB are required. Build the frontend before selecting `-Pui`; a backend-only build intentionally excludes the UI.

## Backend-only quick start

Requirements: Java 21, Maven 3.8+, Docker with Compose, and Python 3 for the development scripts.

Run commands from this repository's root.

```bash
docker compose -f dockers/development/docker-compose.yml up -d --wait
export JWT_SECRET="$(openssl rand -hex 32)"
mvn -s .mvn/settings.xml -Dmaven.test.skip=false package
java -jar bootstrap/target/app.jar
```

Keep the same `JWT_SECRET` in the terminal used to generate tokens. It is read from the environment, never written by these scripts. Restarting with a different secret invalidates previous tokens.

Open [Swagger UI](http://localhost:8080/swagger-ui/index.html) or [OpenAPI JSON](http://localhost:8080/v3/api-docs). Paste a token without the `Bearer ` prefix into Swagger's Authorize dialog.

The bundled Maven settings have no private repositories or mirrors. All dependencies come from Maven Central. The build has no parent in the containing directory.

## Try the complete flow

In another terminal, export the same secret, then generate three local tokens:

```bash
export ADMIN_TOKEN="$(python3 scripts/token.py demo-admin --scope 'catalog review admin')"
export ALICE_TOKEN="$(python3 scripts/token.py alice)"
export BOB_TOKEN="$(python3 scripts/token.py bob)"
python3 scripts/seed.py
```

Seeding creates five fictional records via the API, including two likely duplicate pairs. It is intentionally explicit and additive: use it once per fresh database. A repeated seed creates additional books.

The scheduler runs one hour after startup, then one hour after each completed run. To run the exact same analysis immediately:

```bash
curl -fsS -X POST http://localhost:8080/api/admin/analysis \
  -H "Authorization: Bearer $ADMIN_TOKEN"

curl -fsS 'http://localhost:8080/api/suggestions?status=PENDING' \
  -H "Authorization: Bearer $ALICE_TOKEN"
```

Copy an `id` and one of its `firstBookId`/`secondBookId` fields from the response:

```bash
SUGGESTION_ID='paste-suggestion-id'
BOOK_ID='paste-book-id'

curl -fsS -X POST "http://localhost:8080/api/suggestions/$SUGGESTION_ID/reviews" \
  -H "Authorization: Bearer $ALICE_TOKEN" -H 'Content-Type: application/json' \
  -d '{"decision":"APPROVE"}'

curl -fsS -X POST "http://localhost:8080/api/suggestions/$SUGGESTION_ID/reviews" \
  -H "Authorization: Bearer $BOB_TOKEN" -H 'Content-Type: application/json' \
  -d '{"decision":"APPROVE"}'

curl -fsS "http://localhost:8080/api/books/$BOOK_ID/duplicates" \
  -H "Authorization: Bearer $ALICE_TOKEN"
```

The first vote leaves the suggestion pending. The second makes it `DUPLICATE`. Both books still exist. To reject a suggestion, use `REJECT`; two rejections produce `NOT_DUPLICATE`. A split vote needs a third, distinct reviewer.

## API

API paths require a valid JWT, except the opt-in public demo session endpoint. Documentation and packaged UI assets are public.

| Method | Path | Purpose | Required scope |
|---|---|---|---|
| POST | /api/demo/sessions | Obtain a simulated reviewer's token; only with DEMO_ENABLED=true | Public demo only |
| POST | /api/books | Create a book | catalog |
| GET | /api/books?q=Orchard&page=0&size=20 | List or search title/author | Any valid token |
| GET | /api/books/{id} | Read a book | Any valid token |
| PUT | /api/books/{id} | Replace editable fields using current revision | catalog |
| DELETE | /api/books/{id}?revision=0 | Soft-delete with optimistic concurrency | catalog |
| GET | /api/books/{id}/duplicates | Current, directly confirmed duplicate books | Any valid token |
| GET | /api/suggestions?status=PENDING&page=0&size=20 | List decisions, optionally filtered by status | Any valid token |
| GET | /api/suggestions/{id} | Read a suggestion, its votes and staleness | Any valid token |
| POST | /api/suggestions/{id}/reviews | Vote APPROVE or REJECT | review |
| POST | /api/admin/analysis | Run analysis synchronously | admin |

Book creation body:

```json
{"title":"The Clockwork Orchard","author":"Mira Vale","publicationYear":2022,"isbn":null}
```

Updates use the same fields plus `"revision": 0`, taken from the latest response. A successful update increments the revision. Missing optional fields are cleared. Even an identical update advances the revision and invalidates previous matching decisions.

Title and author must be nonblank and at most 200 characters. Year, if provided, is 1–9999. ISBN is optional metadata with basic character/length validation, not checksum validation and not used for matching.

Lists return arrays, with page numbers starting at zero and sizes from 1 to 100. Book search uses MongoDB's indexed English full-text token search across title and author, not substring or fuzzy search. The fuzzy matcher is separate. Lists use deterministic ordering.

Invalid input/malformed JSON returns `400`, missing records `404`, and duplicate votes, finalized or stale suggestions, concurrent changes, and overlapping analysis return `409`. These application errors use `application/problem+json`. Security failures use standard Spring Security `401`/`403` responses.

## DDD and hexagonal architecture

DDD describes the business model and its consistency boundaries. Hexagonal architecture describes how that model is isolated from HTTP, databases, scheduling and token infrastructure. These are complementary choices, not just folder names. The design follows the inside/outside separation in [Cockburn's original ports-and-adapters article](https://alistair.cockburn.us/hexagonal-architecture).

```mermaid
flowchart LR
    UI[React / curl] --> REST[REST controllers]
    REST --> IN[Input ports]
    JOB[Scheduler] --> IN
    TEST[Framework-free tests] --> IN
    APP[Application services] -. implement .-> IN
    APP --> DOMAIN[Aggregates / value objects / matching]
    APP --> OUT[Output ports]
    MONGO[MongoDB repositories] -. implement .-> OUT
    JWT[JWT token issuer] -. implement .-> OUT
    ID[UUID generator] -. implement .-> OUT
    BOOT[Bootstrap composition root] -. wires .-> APP
    BOOT -. wires .-> MONGO
    BOOT -. wires .-> JWT
```

- **domain**: immutable books, duplicate-suggestion aggregates, reviews, decision rules, normalization and Levenshtein scoring. No Spring or database imports.
- **application**: catalog operations, review workflows, analysis orchestration and repository interfaces. No framework imports.
- **adapters**: HTTP DTOs, JWT validation, scheduled jobs and MongoDB persistence/mappers.
- **bootstrap**: Spring Boot startup and explicit wiring.

Maven enforces the dependency direction: `bootstrap → adapters/* → application → domain`. The domain and application modules have no Spring dependencies. Input ports are small `fun interface` use cases; services implement them, and controllers and scheduled jobs depend on these interfaces. Repository implementations live in the MongoDB adapter.

### Bounded context and ubiquitous language

There is one bounded context: **catalog duplicate resolution**. Here, a book means a catalog record, not a physical copy or a canonical published work. A duplicate means an approved direct relationship between two particular record revisions. It does not mean their contents were merged. Explicit terminology keeps the model within one consistent context; see [Bounded Context](https://martinfowler.com/bliki/BoundedContext.html).

| Term | Meaning in this model |
|---|---|
| Book | Identified catalog record with a revision and active/removed lifecycle |
| Suggestion | A scored, revision-specific pair awaiting or holding a review decision |
| Review | One immutable APPROVE/REJECT vote from a distinct reviewer identity |
| Final decision | Two agreeing votes; a split requires a third reviewer |
| Stale / outdated | Either original identity/revision no longer matches an active book |
| Duplicate relation | A current, finalized DUPLICATE suggestion; not a separate editable aggregate |

### Aggregate roots and invariant protection

An aggregate root owns changes to its consistency boundary, rather than letting callers mutate its internals; see [DDD Aggregate](https://martinfowler.com/bliki/DDD_Aggregate.html). The two roots here are intentionally small:

- [`Book`](domain/src/main/kotlin/io/github/bookresolver/domain/model/book/Book.kt): `create`, `revise` and `delete` express lifecycle operations. Changes increment the revision, timestamps cannot move backward, and a removed book cannot be revised or deleted again. Its constructor is private; there is no public data-class `copy` operation that can silently resurrect a record.
- [`DuplicateSuggestion`](domain/src/main/kotlin/io/github/bookresolver/domain/model/suggestion/DuplicateSuggestion.kt): `propose` requires distinct active books and a qualifying score. `review` owns the one-vote-per-reviewer rule and final-decision lock. The review collection is defensively copied and unmodifiable, including through JVM collection casts. Status is derived from votes, not set by a controller.

`restore` is the explicit persistence-rehydration path used by MongoDB mappers. It validates identities, revisions, scores and review history, including chronology and votes after an earlier final decision. It does not create a new revision or replay business actions. Historical scores can be restored without reevaluating the current candidate threshold. REST clients cannot invoke rehydration or set reviews/status directly.

### Value objects and domain services

- `BookRevision` combines a nonblank book identity and nonnegative revision. Matching also requires the referenced book to be active; unrelated books with equal revision numbers are never considered current.
- `SuggestionPair` is an immutable, canonical ordering of two `BookRevision` values. Ordering keeps each revision attached to its own book. Value equality expresses pair identity and corresponds to MongoDB's unique pair/revision index.
- `SimilarityScore` validates a finite value in `[0, 1]` and owns the documented 0.85 eligibility threshold. It remains a heuristic, not a probability.
- `Review` is an immutable value object owned by the suggestion aggregate. It has no separate repository or independent update endpoint.
- `BookMatcher` and `BkTreeCandidateIndex` are pure domain services for calculations that span records. They know nothing about Spring, JSON, persistence or schedules.

Application services coordinate loading aggregates, invoking their behavior and saving through repository ports. They do not contain HTTP parsing, Mongo queries or JWT signing. Missing records, pagination, use-case orchestration and the analysis execution guard are application concerns; record and voting invariants remain in the domain.

### Ports, adapters and dependency inversion

| Boundary | Contract owned by the application | Concrete collaborator |
|---|---|---|
| Catalog and reviews | Create/Update/Delete/Read/Search and Review input use cases | REST controllers |
| Analysis | `RunAnalysisUseCase` | Manual REST action and scheduler share one service/guard |
| Public demo access | `CreateDemoSessionUseCase` | Demo session controller |
| Aggregate persistence | `BookRepository`, `SuggestionRepository` output ports | MongoDB implementations; in-memory implementations in tests |
| Identity generation | `IdentifierGenerator` output port | UUID implementation wired in bootstrap; deterministic test generator |
| Demo token issuance | `DemoSessionTokenIssuer` output port | JWT signing adapter in REST security; fake issuer in tests |
| Time | Standard-library `Clock` abstraction | UTC clock in bootstrap; fixed clock in tests |

The application declares what it needs; adapters implement those contracts. Domain/application never construct a Mongo client or sign tokens. Demo persona and expiry policy live in `DemoSessionService`; token encoding and signing remain an infrastructure concern. `bootstrap` is the composition root and connects concrete collaborators using constructor injection.

REST DTOs and Mongo documents are separate boundary models. Extension functions in `Mappers.kt` translate them; HTTP responses do not serialize aggregate internals or domain review objects directly. Spring Data types stay inside the MongoDB adapter. Adapters do not import each other. A REST security component can implement an output port even though REST controllers are input adapters: direction describes its role, not its directory name.

### Consistency and pragmatic boundaries

Each aggregate is persisted as one document. A suggestion's reviews and final status change atomically with optimistic version checks; book writes conditionally match the expected revision. Aggregates refer to other roots by identity/revision, not mutable object graphs. `version` on a restored suggestion is an opaque concurrency token, not a MongoDB framework type.

There is no transaction spanning a book edit and a suggestion review. Revision-specific suggestions and stale checks make that limitation explicit: a concurrent book change can make a just-saved decision outdated. Duplicate relations are derived from current approved suggestions, so no second relation store can drift out of sync. There is no event sourcing, distributed transaction, distributed scheduler lease, or event bus in this demo. If external event delivery becomes a requirement, its consistency/delivery contract must be designed separately.

In shared mode the backend is authoritative; frontend disabled buttons and validation are usability aids, not enforcement. The optional personal-browser demo has its own TypeScript simulation and tests. It is not a substitute for server-side domain rules.

### Architecture fitness tests

[`ArchitectureTest`](bootstrap/src/test/kotlin/io/github/bookresolver/bootstrap/ArchitectureTest.kt) checks compiled production references (including method bodies, type signatures and annotations) and declared Maven production dependencies. It enforces framework-free inner layers, ports independent of implementations, controllers/schedulers using input ports, persistence using output ports, cross-adapter isolation, MongoDB technology confinement and single-operation input interfaces. A scanner self-test checks representative forbidden references. These static checks do not inspect reflection or arbitrary runtime-loaded dependencies.

Domain regression tests cover lifecycle protection, canonical revision pairs, identity-aware staleness, immutable reviews, valid history restoration and threshold rules. Application tests use fake repositories/token issuers, a fixed clock and deterministic IDs without starting Spring. Integration tests exercise the unchanged REST contracts and real MongoDB concurrency/index behavior.

### Repository layout

```text
.
├── pom.xml                         # Parent and reactor
├── domain/
│   └── src/main/kotlin/io/github/bookresolver/domain/
│       ├── model/{book,suggestion,shared}/
│       ├── service/
│       └── exception/
├── application/
│   └── src/main/kotlin/io/github/bookresolver/application/
│       ├── port/
│       │   ├── input/{command,query,result}/
│       │   ├── output/
│       │   └── exception/
│       └── service/
├── adapters/
│   ├── rest/
│   │   └── src/main/kotlin/io/github/bookresolver/adapters/rest/
│   │       ├── controller/
│   │       ├── dto/{book,suggestion,shared}/
│   │       ├── security/
│   │       ├── exception/
│   │       ├── swagger/
│   │       └── configuration/
│   ├── mongodb/
│   │   └── src/main/kotlin/io/github/bookresolver/adapters/mongodb/
│   │       ├── impl/
│   │       ├── model/{book,suggestion}/
│   │       └── repository/
│   └── scheduler/
│       └── src/main/kotlin/io/github/bookresolver/adapters/scheduler/
│           ├── SchedulerConfiguration.kt
│           └── analysis/
├── bootstrap/
│   ├── src/main/{kotlin,resources}/
│   └── src/test/{kotlin,resources}/
├── frontend/                       # React, TypeScript, Vite, browser tests
├── dockers/{development,production}/
└── scripts/
```

The tree above emphasizes active packages. Additional empty package directories retain the requested reference layout using `.gitkeep`; they contain no behavior. Tests follow the same module/package layout. MongoDB, REST, and scheduler configuration is loaded from each adapter's `application-<profile>.yml`; bootstrap includes those profiles. The executable is `bootstrap/target/app.jar`.

MongoDB documents and HTTP input/output models belong to their adapters. Mappers stay at each boundary. The domain owns voting rules; the application coordinates repositories.

### Matching decisions

1. Normalize with Unicode NFKD, remove combining marks, lowercase using a locale-independent rule, map common Arabic/Persian letter variants, replace punctuation/whitespace with single spaces, and trim.
2. Calculate normalized Levenshtein similarity separately for title and author: `1 - distance / max(lengths)`. Compare Unicode code points. Empty normalized input scores zero.
3. Average the title and author scores equally. Generate a suggestion at **score >= 0.85**.

The score is a heuristic, not a calibrated probability. Publication year and ISBN do not affect it. Different editions can be suggested; reviewers decide. A BK-tree indexes normalized titles using raw Levenshtein distance, which is a metric. Each qualifying unordered pair is scored once, never a record with itself.

Since the author score is at most 1, a combined score of 0.85 needs a title score of at least 0.70. Candidate search uses the conservative radius `ceil(0.30 * max(queryLength, longestIndexedTitleLength))`, then applies the exact score. This avoids dropping valid matches with unequal title lengths. Multiple books with identical normalized titles share a tree node. Both the Kotlin backend and personal TypeScript demo implement this independently; tests compare candidate results against exhaustive scoring.

The job is bounded to 1,000 active books by default; larger catalogs fail explicitly. BK-tree pruning can reduce scored pairs, but has quadratic worst-case behavior. The returned `compared` count measures candidate pairs receiving the full score, not every tree-distance calculation. No proprietary matching code or dependencies are included.

### Voting and persistence decisions

- A reviewer is identified exclusively by the JWT `sub` claim.
- Each reviewer can vote once per suggestion. Votes are immutable.
- The first side to collect two votes finalizes the decision. At most three votes are needed.
- A suggestion's sorted book IDs and book revisions form a unique indexed key. Repeated or competing analysis runs cannot insert the same pair/revisions twice.
- Reviews and their status are saved in a single MongoDB document using optimistic locking. Conflicting writes return 409; clients reload and retry.
- Book updates/deletions use a conditional revision check. Deletion is soft and excludes the book from catalog/search/analysis.
- Suggestions store the revisions they were evaluated against. After either book changes or is deleted, historical suggestions remain readable with `stale: true`, cannot receive new votes, and stop contributing to current duplicate relations.
- The next analysis may generate a fresh suggestion for the new revisions. Historical decisions are never silently copied to edited records.
- Duplicate relations are direct approved pairs, not transitive clusters. There is no canonical record selection or merge.
- A book can change during analysis or voting. Decisions remain tied to their original revisions and are marked stale on subsequent reads; this demo does not claim a cross-document transactional snapshot.
- A shared atomic guard excludes overlapping manual/scheduled analysis inside one process and is released in `finally`. Deploy one application instance. MongoDB indexes and optimistic locking still protect persisted uniqueness and votes, but there is no distributed job lease.

Single-document writes are atomic, so local MongoDB does not require a replica set. The scheduler logs run counts or failures. Manual analysis returns counts of books, comparisons, and newly created suggestions.

## Local authentication

`scripts/token.py` generates HS256 JWTs valid for one hour. The API verifies signature, expiry, issuer `book-resolver-local`, audience `book-resolver`, and a nonblank subject. Tokens require an expiration claim. Supported scopes are `catalog`, `review`, and `admin`.

By default, there is no public token issuer. Whoever holds the development signing secret can mint identities. Never publish your secret or generated tokens. Real production account management would require an identity provider and independently authenticated users.

`DEMO_ENABLED=true` explicitly enables `POST /api/demo/sessions` with `{"persona":"alex"}`, `mira`, or `jonah`. It issues one-hour, server-signed tokens with catalog/review/admin scopes. The secret never leaves the backend. The browser keeps tokens only in memory. Reconnect through Workspace settings when a session expires. Demo mode also seeds an empty catalog at startup; it never overwrites an existing active catalog. Shared demo data is not reset from the UI. The normal default remains `false`, and tests verify the public endpoint is absent in that configuration.

## Configuration

| Environment variable | Default | Meaning |
|---|---|---|
| JWT_SECRET | Required, at least 32 bytes | Local HS256 signing secret |
| DEMO_ENABLED | false | Public simulated reviewers and fictional startup data; production demo Compose opts in |
| CORS_ALLOWED_ORIGINS | localhost/127.0.0.1 on port 5173 | Comma-separated browser origins; empty for same-origin deployment |
| MONGODB_URI | mongodb://localhost:27017/book_resolver | Database connection |
| ANALYSIS_ENABLED | true | Enable automatic analysis; manual endpoint remains available |
| ANALYSIS_DELAY_MS | 3600000 | Initial delay and delay between completed runs |
| ANALYSIS_MAX_BOOKS | 1000 | Active-catalog cap, allowed range 2–10000 |
| SERVER_PORT | 8080 | HTTP port |

Compose binds MongoDB to localhost and stores data in a named volume. `docker compose -f dockers/development/docker-compose.yml down` stops the database while retaining that volume.

MongoDB 8 has a documented startup incompatibility with Linux kernels 6.19–7.0.13; see the [official release notes](https://www.mongodb.com/docs/v8.0/release-notes/8.0/). For local development on an affected host, you can select MongoDB 7 with `export MONGODB_IMAGE=mongo:7.0` before running Compose or tests. Use a separate Compose project, such as `docker compose -f dockers/development/docker-compose.yml -p book-resolver-mongo7 up -d --wait`, to get a fresh volume; never open a MongoDB 8 data volume with version 7. The default and CI remain on MongoDB 8.

## Tests

```bash
mvn -s .mvn/settings.xml -Dmaven.test.skip=false test
mvn -s .mvn/settings.xml -Dmaven.test.skip=false verify
```

`test` runs domain, application and architecture tests without Docker across the reactor. Use `mvn -s .mvn/settings.xml -pl domain test -Dmaven.test.skip=false` for just domain tests. `verify` also runs integration tests using a real MongoDB container (8 by default, overridable with `MONGODB_IMAGE`), actual signed JWTs, Spring MVC, indexes, concurrency checks and scheduler invocation. Docker must be available; integration tests fail rather than silently skip when it is unavailable.

GitHub Actions runs `verify` on Java 21. Tests are enabled by default. The MongoDB tests use an isolated disposable database; they never use your Compose data.

Frontend verification (Node.js 24+):

```bash
cd frontend
npm ci
npm test
npm run build
npx playwright install chromium
npm run test:e2e
```

For an already-installed Chrome, use `PLAYWRIGHT_CHANNEL=chrome npm run test:e2e`. Browser tests exercise CRUD, review locks, split decisions, staleness, import/export, reset and the matching lab on desktop and mobile. CI runs these separately from Maven. To verify an already-running shared demo through two independent browser sessions, run `LIVE_URL=http://localhost:8080 npm run test:live`; this creates then soft-deletes two fictional test books.

## Deliberate boundaries

No ontology, external ingestion, generated clients, record merging, multi-instance scheduling, or production account management. Public personas simulate independent reviews for visitors; they do not establish real-world independence. The core demonstration is: create similar records → analyze → collect distinct reviews → read confirmed duplicate relations. Hosting an open playground requires operational monitoring and abuse protection; see the deployment checklist.
