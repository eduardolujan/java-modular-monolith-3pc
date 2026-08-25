# Java Modular Monolith — Three-Phase Commit with PostgreSQL

An executable Java 21 demonstration of an application-level Three-Phase Commit (3PC) protocol. The modular monolith coordinates two independently persisted participants: Orders and Payments, each backed by its own PostgreSQL database.

> PostgreSQL does not implement native 3PC. This project makes the protocol messages and durable participant states explicit in Java. It is an educational model, not a replacement for XA/2PC, Saga, or transactional outbox patterns.

## Quick start

Requirements: Docker with Compose support.

```bash
docker compose up --build
```

Create an order:

```bash
curl -i http://localhost:8081/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"customer-123","amount":100.00}'
```

The response includes the protocol transaction ID, generated order and payment IDs, final outcome, and event trace. Data remains available in the `orders-data` and `payments-data` Docker volumes.

Stop the application while preserving data with `docker compose down`. To also delete the demo data, use `docker compose down -v`.

## Modules

| Module | Responsibility |
| --- | --- |
| `shared` | Participant contract, states, protocol result, and 3PC coordinator. |
| `orders` | In-memory test participant and durable PostgreSQL Orders participant. |
| `payments` | In-memory test participant, durable PostgreSQL Payments participant, and demo failure hooks. |
| `bootstrap` | JDK HTTP server, environment configuration, and module composition. |

## Local development

Start only PostgreSQL, then run the application with Gradle:

```bash
docker compose up -d orders-db payments-db
./gradlew :bootstrap:run
```

Run formatting and tests:

```bash
./gradlew spotlessApply test
./gradlew spotlessCheck
```

## Documentation

- [Architecture](docs/architecture.md)
- [Protocol and failure behavior](docs/protocol.md)
- [PostgreSQL persistence and configuration](docs/persistence.md)
- [Operations and testing](docs/operations.md)

## Limitations

3PC assumes bounded delays and reliable failure detection. Network partitions and arbitrary failures can still produce inconsistent or unresolved states. This demo persists participant state, but the coordinator event log remains in memory and automatic recovery/retry is not implemented. See the detailed documentation before using these ideas in a production design.
