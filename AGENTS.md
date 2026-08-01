# Repository Guidelines

## Project Structure & Module Organization

AuthMax is a Spring Boot 3.5 / Java 21 multi-tenant authentication service. Main code lives under `src/main/java/ru/hbb/authmax/`, organized by layer: `controller/`, `service/`, `repository/`, `entity/`, `security/`, `config/`, `dto/`, and `exception/`. Static admin dashboard assets are in `src/main/resources/static/admin/`. Configuration files are in `src/main/resources/`, with test overrides in `src/test/resources/application-test.properties`. Database schema changes are managed only through Flyway migrations in `src/main/resources/db/migration/`. Tests mirror the main package under `src/test/java/ru/hbb/authmax/`.

## Build, Test, and Development Commands

Use the Maven wrapper:

```bash
./mvnw clean install
./mvnw spring-boot:run
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=dev"
./mvnw package
./mvnw test
./mvnw test -Dtest=JwtServiceTest
./mvnw test -Dtest=JwtServiceTest#shouldGenerateValidAccessToken
```

`clean install` builds and runs tests. `spring-boot:run` starts the service; the `dev` profile seeds local users. `package` writes the runnable jar to `target/`. Tests that use Testcontainers require Docker. Start local PostgreSQL with `docker-compose up -d` and copy `env.example` to `env` before local runs.

## Coding Style & Naming Conventions

Follow existing Java conventions: 4-space indentation, package names in lowercase, classes in `PascalCase`, methods and fields in `camelCase`, constants in `UPPER_SNAKE_CASE`. Prefer constructor injection and existing Spring/Lombok patterns. Controllers should return `ApiResponse<T>`; errors should flow through `GlobalExceptionHandler` by throwing `AuthmaxException` subclasses. Configuration should use typed `@ConfigurationProperties` records where possible. Never change schema by editing entities alone; add a new `V*__description.sql` migration.

## Testing Guidelines

Tests use JUnit 5, Spring Boot Test, AssertJ, Mockito, Spring Security Test, and Testcontainers. Name test classes `*Test` or `*IntegrationTest`, and use descriptive method names such as `shouldRejectExpiredToken`. Keep unit tests close to the changed service/entity/config code, and add integration tests when repositories, security filters, controllers, or migrations are affected. Run `./mvnw test` before submitting.

## Commit & Pull Request Guidelines

Git history follows Conventional Commits, for example `feat(avatar): ...`, `fix(jwt): ...`, and `docs(avatar): ...`. Keep commits scoped and imperative. Pull requests should describe the behavior change, list test commands run, call out migration/config changes, and include screenshots when touching `src/main/resources/static/admin/`. Link related issues or specs, such as files under `docs/superpowers/`, when applicable.

## Security & Configuration Tips

Do not commit real secrets. Use environment variables documented in `env.example`. Treat JWT secrets, admin keys, SMTP credentials, and S3 credentials as sensitive. Keep tenant-specific behavior tenant-scoped through `TenantContext` and existing service boundaries.
