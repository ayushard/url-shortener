# Distributed URL Shortener

A production-minded, API-first URL shortener built with Java 21, Spring Boot, PostgreSQL, Redis, and JWT authentication. The project focuses on secure link management, fast redirect resolution, asynchronous analytics tracking, and containerized local development.

This repository currently ships as a backend service rather than a user-facing web app. The main interactive interface is Swagger UI, which lets you register users, authenticate, create short URLs, and explore the API without building a separate frontend.

## Why This Project Stands Out

This URL shortener is designed to demonstrate backend engineering fundamentals that matter in production systems:

- secure stateless authentication for protected endpoints
- collision-free short code generation backed by PostgreSQL sequences
- Redis-backed cache-first redirects for fast lookups
- event-driven analytics capture that does not block redirect responses
- rate limiting to protect write-heavy endpoints from abuse
- Dockerized local setup for fast onboarding and consistent environments

## Key Features

### 1. JWT Authentication and Authorization

Users can register and log in through dedicated authentication endpoints. After login, the API issues a JWT token that is used to access protected URL management and analytics endpoints. Spring Security is configured for stateless authentication, so the service does not rely on server-side sessions.

### 2. Collision-Free Short URL Generation

When a custom alias is not provided, the service generates a short code from a PostgreSQL sequence. The numeric sequence value is converted into a compact Base62 string, which gives predictable uniqueness without random collision checks.

### 3. Custom Aliases

Users can optionally provide human-friendly aliases such as `/myresume` instead of relying on generated Base62 codes. The service validates alias uniqueness before saving the URL.

### 4. User-Owned URL Management

Authenticated users can create, list, update, and delete only their own shortened URLs. Ownership is enforced in the service layer so users cannot modify another user's links.

### 5. Redis Cache-First Redirect Lookup

Redirect requests first check Redis for an existing mapping. On a cache miss, the service falls back to PostgreSQL, validates the URL, and stores the redirect data in Redis for future requests. This reduces database load for frequently accessed short links.

### 6. Expiration and Active-State Validation

Each shortened URL supports an optional expiration timestamp and an active flag. Redirects are blocked if the URL is inactive or has expired, which makes the service safer for time-bound or revoked links.

### 7. Asynchronous Analytics Tracking

Every successful redirect publishes an analytics event containing the URL id, client IP, user agent, and referrer. An asynchronous event listener persists the event and increments click counts without slowing down the redirect response path.

### 8. Analytics Summary and Top Links

The API exposes per-link analytics for authenticated owners, including total clicks and clicks recorded today. It also provides a public leaderboard-style endpoint for the top URLs by click count.

### 9. Rate Limiting for URL Creation

The service applies Bucket4j-based IP rate limiting to `POST /api/urls`, helping protect the creation endpoint from abuse or accidental traffic spikes.

### 10. Flyway-Managed Database Schema

Database tables, indexes, and the sequence used for short code generation are managed through Flyway migrations. This keeps schema setup versioned, repeatable, and production-friendly.

### 11. Dockerized Local Development

The repository includes both a `Dockerfile` and `docker-compose.yml`, so the app, PostgreSQL, and Redis can be started together with a single command.

### 12. Built-In API Docs and Monitoring

Swagger/OpenAPI provides interactive API exploration, while Spring Boot Actuator exposes operational endpoints including Prometheus-compatible metrics.

## Tech Stack

- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- PostgreSQL
- Redis
- Flyway
- Bucket4j
- REST Assured
- Testcontainers
- Swagger / OpenAPI
- Spring Boot Actuator
- GitHub Actions

## Architecture Overview

At a high level, requests flow through the system like this:

1. A client calls a controller endpoint.
2. Spring Security validates JWTs for protected routes.
3. The rate limiting filter protects `POST /api/urls`.
4. Services execute business logic using PostgreSQL and Redis.
5. Redirect requests publish analytics events.
6. An asynchronous listener persists analytics data and updates click counts.

```mermaid
graph TD
    Client[Client / API Consumer] --> Controller[Spring MVC Controllers]
    Controller --> Security[JWT Security Filter Chain]
    Controller --> RateLimit[Bucket4j Rate Limiting]
    Security --> Services[Service Layer]
    RateLimit --> Services
    Services --> Postgres[(PostgreSQL)]
    Services --> Redis[(Redis Cache)]
    Controller --> EventBus[ApplicationEventPublisher]
    EventBus --> Listener[Async Analytics Listener]
    Listener --> Postgres
```

## Data Model

The application revolves around three core tables:

- `users`: stores authenticated users and roles
- `urls`: stores long URLs, short codes, custom aliases, ownership, click count, and lifecycle metadata
- `analytics_events`: stores click-level tracking records for redirects

```mermaid
erDiagram
    USERS {
        UUID id PK
        VARCHAR username
        VARCHAR email
        VARCHAR password
        VARCHAR role
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }
    URLS {
        UUID id PK
        TEXT long_url
        VARCHAR short_code
        VARCHAR custom_alias
        BIGINT click_count
        BOOLEAN is_active
        TIMESTAMP expires_at
        UUID user_id FK
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }
    ANALYTICS_EVENTS {
        UUID id PK
        UUID url_id FK
        VARCHAR ip_address
        TEXT user_agent
        TEXT referrer
        TIMESTAMP clicked_at
    }

    USERS ||--o{ URLS : creates
    URLS ||--o{ ANALYTICS_EVENTS : tracks
```

## API Workflow

Because this is currently an API-first backend, the typical usage flow looks like this:

1. Register a user with `POST /api/auth/register`
2. Log in with `POST /api/auth/login`
3. Use the returned JWT to call `POST /api/urls`
4. Open the generated short URL in a browser or HTTP client
5. Retrieve analytics with `GET /api/analytics/{urlId}`

## Main Endpoints

### Authentication

- `POST /api/auth/register`
- `POST /api/auth/login`

### URL Management

- `POST /api/urls`
- `GET /api/urls`
- `PUT /api/urls/{id}`
- `DELETE /api/urls/{id}`

### Redirects

- `GET /{shortCode}`

### Analytics

- `GET /api/analytics/{urlId}`
- `GET /api/analytics/top`

## Running the Project

### Prerequisites

- Docker and Docker Compose, or
- Java 21 with local PostgreSQL and Redis

### Option 1: Run with Docker Compose

This is the fastest way to start the full stack locally:

```bash
docker-compose up -d --build
```

Services exposed after startup:

- Application: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- API Docs: `http://localhost:8080/v3/api-docs`
- Prometheus Metrics: `http://localhost:8080/actuator/prometheus`

### Option 2: Run Locally

Start PostgreSQL and Redis separately, then run:

```bash
./mvnw spring-boot:run
```

The default configuration expects:

- PostgreSQL on `localhost:5432`
- database name `urlshortener`
- database user `postgres`
- database password `postgres`
- Redis on `localhost:6379`

These values can be overridden through environment variables:

- `DB_HOST`
- `DB_PORT`
- `DB_NAME`
- `DB_USER`
- `DB_PASSWORD`
- `REDIS_HOST`
- `REDIS_PORT`
- `JWT_SECRET`

## Example Usage

### 1. Register

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","email":"demo@example.com","password":"secret123"}'
```

### 2. Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"secret123"}'
```

Copy the `token` from the login response and use it as a Bearer token.

### 3. Create a Short URL

```bash
curl -X POST http://localhost:8080/api/urls \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"longUrl":"https://example.com","customAlias":"myresume"}'
```

### 4. Open the Redirect URL

Visit:

```text
http://localhost:8080/myresume
```

### 5. Fetch Analytics

```bash
curl -X GET http://localhost:8080/api/analytics/{urlId} \
  -H "Authorization: Bearer YOUR_TOKEN"
```

## Testing

The repository includes:

- a Base62 encoder unit test
- backend hardening integration tests for cache invalidation and concurrency-safe analytics updates
- Testcontainers-based integration bootstrapping for PostgreSQL and Redis
- REST Assured API coverage for authentication, URL management, redirects, analytics, authorization, and rate limiting
- end-to-end workflow coverage across register, login, create, redirect, and analytics flows

To run tests:

```bash
./mvnw test
```

## Automated Testing

The project includes a professional automated testing layer designed to validate real application behavior without relying on local database or Redis installations.

### Test Stack

- JUnit 5 for test execution
- REST Assured for HTTP API automation
- Spring Boot test support for application-context testing
- Testcontainers for PostgreSQL and Redis integration environments

### What Is Covered

- authentication and JWT-based access control
- positive and negative registration/login scenarios
- protected endpoint access with and without authentication
- URL creation, retrieval, update, and deletion
- redirect behavior and `Location` header verification
- analytics collection after redirects
- Redis-backed cache population and invalidation behavior
- cache invalidation after URL update and delete operations
- concurrency-safe click count verification for async analytics processing
- Bucket4j rate limiting using the application's configured limit
- end-to-end API workflow coverage

### Integration Environment

Tests start:

- a PostgreSQL Testcontainer
- a Redis Testcontainer
- the Spring Boot test context with Flyway migrations applied automatically

This means the suite does not depend on your local PostgreSQL or Redis setup.

### Running Tests Locally

Prerequisites:

- Java 21
- Docker running locally, because Testcontainers needs access to Docker

Then run:

```bash
./mvnw test
```

If the Maven wrapper is not available in your shell environment, `mvn test` works as well when Maven is installed locally.

### CI

The repository includes a GitHub Actions workflow at `.github/workflows/tests.yml` that runs the complete automated test suite on:

- `push`
- `pull_request`

The workflow:

- checks out the repository
- sets up Java 21 with Maven dependency caching
- makes the Maven wrapper executable on Linux runners
- runs the full suite with `./mvnw test`

Because the integration tests use Testcontainers, Docker availability is required both locally and in CI.

## Performance and Hardening Updates

Recent backend hardening changes included:

- Redis cache invalidation wired into URL update and delete flows
- atomic database-side click count increments to avoid lost updates under concurrent redirects
- explicit async executor configuration for analytics event processing
- production-safe runtime tuning for datasource pooling, Redis timeouts, and Tomcat threads
- SQL logging disabled by default and `spring.jpa.open-in-view` disabled for safer backend behavior

## Implementation Notes and Current Gaps

To keep this README accurate, the following limitations are worth calling out:

- There is no dedicated frontend UI yet; this repository currently exposes a backend API plus Swagger UI.
- The top URLs endpoint exists, but it returns overall top URLs by click count rather than top URLs limited to the last 7 days.
- Rate limiting is in-memory and instance-local, so it is not yet distributed across multiple application replicas.
- Invalid or expired JWT handling currently reflects the existing filter behavior and is covered by tests as implemented today.
- The test suite depends on Docker/Testcontainers, so `mvn test` will fail if Docker is not running or reachable.

## Documentation and Observability

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Actuator metrics: `http://localhost:8080/actuator/prometheus`

## Future Improvements

Natural next steps for this project include:

- adding a frontend interface for end users
- strengthening test coverage across auth, redirects, caching, and analytics
- making rate limiting distributed through Redis or another shared store
- expanding analytics windows and aggregation options
- improving invalid and expired JWT error handling to return cleaner client-facing responses
