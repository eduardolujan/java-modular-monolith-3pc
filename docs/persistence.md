# PostgreSQL Persistence and Configuration

## Database ownership

Orders and Payments use separate PostgreSQL instances in Compose.

| Participant | Host port | Database | User | Volume |
| --- | ---: | --- | --- | --- |
| Orders | `5433` | `orders` | `orders` | `orders-data` |
| Payments | `5434` | `payments` | `payments` | `payments-data` |

Default passwords equal usernames for local demonstration only. Use proper secret management outside local development.

## Schema

Each participant creates its tables on startup with idempotent DDL. Both databases contain `protocol_transactions` with `transaction_id`, `state`, and `updated_at` columns. Orders stores `id`, `customer_id`, `status`, and `transaction_id`. Payments stores `id`, positive `amount`, `status`, and `transaction_id`. Business status mirrors protocol state for direct inspection. Production deployments should replace startup DDL with versioned migrations.

## Environment variables

| Variable | Default |
| --- | --- |
| `ORDERS_DB_URL` | `jdbc:postgresql://localhost:5433/orders` |
| `ORDERS_DB_USER` | `orders` |
| `ORDERS_DB_PASSWORD` | `orders` |
| `PAYMENTS_DB_URL` | `jdbc:postgresql://localhost:5434/payments` |
| `PAYMENTS_DB_USER` | `payments` |
| `PAYMENTS_DB_PASSWORD` | `payments` |
| `HTTP_PORT` | `8081` |

## Inspecting data

```bash
docker compose exec orders-db psql -U orders -d orders -c 'select * from orders order by id;'
docker compose exec payments-db psql -U payments -d payments -c 'select * from payments order by id;'
docker compose exec payments-db psql -U payments -d payments -c 'select * from protocol_transactions order by updated_at;'
```

Named volumes survive `docker compose down`. Use `docker compose down -v` only to delete demo data.
