# Architecture

## Purpose

The project demonstrates Three-Phase Commit inside a modular Java application while keeping participating resources physically independent. It favors visible protocol behavior over framework abstraction.

## Runtime topology

Docker Compose starts `app`, `orders-db`, and `payments-db`. All Java modules run in one JVM, but Orders and Payments own separate PostgreSQL databases and credentials. Cross-module persistence is prohibited because neither participant receives the other database connection.

## Dependency direction

```text
bootstrap ──> orders ──> shared
          └─> payments ─> shared
```

`shared` defines `ThreePhaseParticipant`, `ParticipantState`, `ProtocolResult`, and `ThreePhaseCommitCoordinator`. Feature modules implement the participant port. `bootstrap` constructs PostgreSQL adapters and exposes the HTTP endpoint.

## Request flow

1. `POST /orders` validates required fields.
2. Bootstrap stages an order and payment in request-local context.
3. The coordinator generates a transaction ID.
4. It asks every participant to vote in `CAN_COMMIT`.
5. A unanimous vote advances participants to `PRE_COMMITTED`.
6. Successful acknowledgements trigger `DO_COMMIT`.
7. HTTP returns `201` for `COMMITTED` and `409` for `ABORTED` or `IN_DOUBT`.

## Design boundaries

- The JDK HTTP server keeps the protocol free from framework concerns.
- JDBC uses short local transactions for each durable state transition.
- Participant states are durable; the coordinator log is not yet durable.
- In-memory participant implementations remain deterministic unit-test fixtures.
- Thread-local staging assumes synchronous execution on the request thread.

## Production gaps

A production design requires a durable coordinator log, idempotency, retries, timeouts, authentication, secrets management, connection pooling, migrations, observability, concurrency controls, and recovery for `IN_DOUBT` transactions. Most systems should evaluate XA/2PC, Saga, or transactional outbox before implementing a custom protocol.
