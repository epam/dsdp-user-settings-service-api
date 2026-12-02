# AGENTS.md

This file provides guidance to agentic coding assistants working in this repository.

> Global code style, Javadoc rules, environment-config policy, Git conventions, and prohibited
> operations live in the user-level CLAUDE.md (`~/.claude/CLAUDE.md`). This file covers only what
> is specific to this project.

## What this project is

Spring Boot 4.1 **web application** that provides REST API for managing user account settings (email,
phone, notification preferences, channels, OTP settings, etc.). The service integrates with PostgreSQL,
Redis, Kafka, and provides audit trails. It is a standalone microservice, not a library or starter.

There are no Maven submodules — single-module project, Java 21.

## Build & Test Commands

```shell
mvn verify                                      # full build: unit + IT + checkstyle + coverage
mvn package -DskipTests                         # build without tests
mvn test                                        # unit tests only
mvn failsafe:integration-test                   # IT only
mvn test -Dtest=YourTestClass                   # single unit test class
mvn test -Dtest=YourTestClass#methodName        # single unit test method
mvn failsafe:integration-test -Dit.test=YourIT  # single IT class
```

## Code Style

### General
- Java 21, Spring Boot 4.1; follow Google Java Style Guide
- **2-space indentation**, max **120-character line length**, UTF-8 encoding
- Prefer constructor injection — never `@Autowired` on fields
- Use `var` for local variables where the type is obvious from context

### Imports — CRITICAL
- **NEVER** use fully qualified class names inline (e.g., `java.util.List`, `java.util.Map`)
- Always add an `import` statement and use the short name: `List`, `Map`, `Optional`
- Organize imports: static imports last, no wildcard imports

### Lombok
Use Lombok to reduce boilerplate; observed patterns in this codebase:
- `@Slf4j` — on every class that logs
- `@RequiredArgsConstructor` — on `@Component`/`@Configuration` classes with `final` fields
- `@Getter` / `@Setter` — on `@ConfigurationProperties` beans
- `@Builder` — on immutable data holders
- Do **not** mix `@RequiredArgsConstructor` with a manually written constructor

### Naming Conventions
- Classes: `PascalCase`
- Methods and variables: `camelCase`
- Constants: `UPPER_SNAKE_CASE`
- Packages: `lowercase`
- Unit test classes: `*Test.java`; integration test classes: `*IT.java`

### Javadoc — CRITICAL
- **Always** use `/** */` Javadoc for: classes/interfaces (purpose, responsibilities), public and
  package-private methods (`@param`, `@return`, `@throws`), and non-obvious fields
- **Never** use `//` comments to describe what a class or method does — only for short inline
  clarifications inside method bodies (e.g., explaining a tricky expression)
- Use `{@link}`, `{@code}`, `<p>`, `<pre>`, `<ul>/<li>` tags for structure in complex Javadocs

### Environment-Specific Values — CRITICAL
- **Never** hardcode environment-specific defaults (URLs, bucket names, credentials) in Java code
  or Spring `application.yaml` placeholders
- Use `${ENV_VAR}` (no `:default`), not `${ENV_VAR:some-default}`
- `@ConfigurationProperties` fields must be `null` by default — let Spring fail fast if missing
- **Exception:** `application-local.yaml`, `application-test.yaml`, and IT test profiles under
  `src/it/resources` may use localhost defaults

### Spring Annotations
- Use `@ConditionalOnProperty`, `@ConditionalOnBean`, `@ConditionalOnMissingBean` to guard beans
- Register auto-configurations via
  `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
- Beans are discovered by `@ComponentScan` rooted at the `com.epam.digital.data.platform.settings.api`
  package — **do not move classes outside this subtree** without updating the scan

## Error Handling

Exception handling is performed through `GlobalExceptionHandler` which maps exceptions to appropriate
HTTP responses. The application follows standard REST conventions for error responses with structured
error payloads.

## Architecture

### Application entry point

`UserSettingsServiceApiApplication` is the main Spring Boot entry point with `@SpringBootApplication`.
The application manages user account settings through REST API endpoints and persists data in PostgreSQL,
with Redis for caching and Kafka for event publishing.

### Package layout under `com.epam.digital.data.platform.settings.api`

- `controller/` — REST API endpoints for managing user settings, notification preferences, channels, OTP requests
- `service/` — Business logic layer with interfaces in `service/` and implementations in `service/impl/`
- `repository/` — Spring Data JPA repositories for database access (PostgreSQL)
- `entity/` — JPA entities mapped to database tables
- `model/` — DTO classes for API requests/responses
- `converter/` — Converters between entities and DTOs
- `audit/` — Audit event logging and `SettingsAuditFacade` for recording changes to user settings
- `config/` — Spring configuration beans (Redis, Kafka, RateLimit, OpenAPI/Swagger, Security)
- `exception/` — Custom exception classes and error handling
- `interceptor/` — HTTP interceptors for request/response processing
- `util/` / `utils/` — Utility helper classes

### Request flow (HTTP → database → response)

1. HTTP request arrives at REST controller
2. Controller calls service layer for business logic
3. Service interacts with repositories for data access
4. Changes are persisted to PostgreSQL
5. Audit events are recorded via `SettingsAuditFacade`
6. Events are published to Kafka topics
7. Response is serialized and returned to client

### Configuration prefixes

- `spring.data.redis.*` — Redis connection (using Sentinel) via `RedisConfig`
- `spring.kafka.*` — Kafka broker configuration for event publishing
- `spring.datasource.*` — PostgreSQL connection pool
- `springdoc.*` — OpenAPI/Swagger documentation
- `platform.security.*` — Security and whitelist configuration
- `management.tracing.*` — Distributed tracing with Zipkin
- `probes.liveness.*` — Kubernetes liveness probe settings

### Rate Limiting

Rate limiting for OTP requests is configured via `OtpRateLimitProperties` using Bucket4j library.
Configuration is environment-specific and managed through `application.yaml`.

## Testing Conventions

- **Unit tests** — `src/test/java/`, named `*Test.java`, JUnit 5 + Mockito, **no Spring context**.
  - `@ExtendWith(MockitoExtension.class)`, `@DisplayName` on class and every `@Test` method
  - Group related tests in `@Nested` inner classes
  - Use `Awaitility` for async assertions (`await().atMost(...).untilAsserted(...)`)
- **Integration tests** — `src/it/java/`, named `*IT.java`, run by Failsafe.
  - `@SpringBootTest` with explicit class list; `@ActiveProfiles` to select YAML profile
  - `embedded-postgres` for PostgreSQL-backed tests
  - `embedded-redis` for Redis-backed tests
  - Use Scenario-based mocks/stubs to test specific workflows; assert with `Awaitility` at most 2 seconds
- **Sonar coverage exclusions** (already in `pom.xml`): `**/model/**/*`, `**/config/**/*`, 
  `**/exception/**/*`, `**/audit/dto/**/*`, `**/controller/internal/**/*`, `**/UserSettingsServiceApiApplication*`. 
  Do not add coverage for these.

## Things to know before changing code

- **Auto-config contract:** beans are discovered by `@ComponentScan` rooted at `com.epam.digital.data.platform.settings.api` —
  moving a class outside that subtree silently disables it.
- **Git commits:** format `[TICKET-ID] Short description` (imperative mood, ≤ 72 chars first line).
  Always run `mvn verify` before committing.
