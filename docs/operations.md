# Operations and Testing

## Build and quality checks

Java 21 is required.

```bash
./gradlew clean test spotlessCheck
./gradlew spotlessApply
```

Spotless applies Google Java Format, removes unused imports, trims trailing whitespace, and requires a final newline in every Java source set.

## Docker Compose

```bash
docker compose up --build
docker compose logs -f app orders-db payments-db
docker compose down
```

Compose waits for both PostgreSQL health checks before starting the application. The API is available at `http://localhost:8081/orders`.

## Local JVM

```bash
docker compose up -d orders-db payments-db
./gradlew :bootstrap:run
```

Default JDBC URLs target the Compose host ports. Override environment variables for other databases.

## Automated tests

Unit tests cover coordinator success, negative votes, pre-commit failure, in-doubt behavior, in-memory participant transitions, cleanup, failure injection, and HTTP value extraction. They do not require Docker. A complete acceptance check additionally starts Compose, sends success and failure requests, and inspects both databases.

## Troubleshooting

- For database startup failures, inspect `docker compose ps` and service logs.
- If ports `5433`, `5434`, or `8081` are occupied, change host mappings in `compose.yaml`.
- Reset stale demo state with `docker compose down -v`.
- `IN_DOUBT` is a protocol outcome; inspect both participant tables before manual recovery.
