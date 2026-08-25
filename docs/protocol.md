# Protocol and Failure Behavior

## Phases

### CanCommit

Each participant validates staged work and writes its business row plus a `WAITING` protocol record in one local PostgreSQL transaction. A `NO` vote causes the coordinator to abort participants that have not committed.

### PreCommit

After unanimous `YES` votes, each participant changes its protocol and business row to `PRE_COMMITTED`. A failure before all acknowledgements causes an abort broadcast.

### DoCommit

After every participant acknowledges `PRE_COMMIT`, each changes its rows to `COMMITTED`. A failure during this phase returns `IN_DOUBT`; rollback would be unsafe because a previous participant may already have committed.

```text
INITIAL -> WAITING -> PRE_COMMITTED -> COMMITTED
                    \-> ABORTED
          \-------------------------> ABORTED
```

## Demo failure injection

The optional `X-Demo-Failure` header supports:

| Value | Behavior | Outcome |
| --- | --- | --- |
| `CAN_COMMIT` | Payments votes `NO`. | `ABORTED` |
| `PRE_COMMIT` | Payments rejects pre-commit. | `ABORTED` |
| `DO_COMMIT` | Payments fails after commit begins. | `IN_DOUBT` |

```bash
curl -i http://localhost:8081/orders \
  -H 'Content-Type: application/json' \
  -H 'X-Demo-Failure: DO_COMMIT' \
  -d '{"customerId":"customer-1","amount":25.00}'
```

With `DO_COMMIT`, Orders may be `COMMITTED` while Payments remains `PRE_COMMITTED`. The response exposes uncertainty instead of claiming an atomic rollback that did not occur.

## PostgreSQL semantics

PostgreSQL prepared transactions implement part of a two-phase commit workflow; PostgreSQL does not provide native Three-Phase Commit. This project persists application-defined protocol states using ordinary local transactions. It is neither XA nor proof that 3PC is safe under network partitions.
