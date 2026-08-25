# Java Modular Monolith — Three-Phase Commit (3PC) demo

Una solución educativa y ejecutable para explorar **Three-Phase Commit** en un monolito modular Java 21. Conserva los límites `orders`, `payments`, `shared` y `bootstrap` del proyecto 2PC, pero cambia el coordinador XA/Narayana por un coordinador explícito del protocolo 3PC.

## Importante: qué es y qué no es

El proyecto vecino `java-modular-monolith-2pc` usa XA/JTA y dos PostgreSQL reales: es la alternativa indicada cuando se necesita atomicidad entre recursos XA.

No hay una variante estándar de XA/JTA que transforme 2PC en 3PC. Este repositorio **no simula que PostgreSQL o Narayana hagan 3PC**. Implementa el protocolo de forma visible en memoria para estudiar sus tres mensajes y sus decisiones. El protocolo 3PC requiere límites de tiempo y comunicación síncrona fiables; bajo particiones de red o fallos arbitrarios puede perder consistencia. Por ello, en sistemas reales normalmente se prefiere 2PC/XA, Saga u outbox.

## Protocolo

```mermaid
sequenceDiagram
  participant C as Cliente
  participant X as Coordinador 3PC
  participant O as Orders
  participant P as Payments
  C->>X: POST /orders
  X->>O: CanCommit?
  X->>P: CanCommit?
  O-->>X: YES
  P-->>X: YES
  X->>O: PreCommit
  X->>P: PreCommit
  O-->>X: ACK
  P-->>X: ACK
  X->>O: DoCommit
  X->>P: DoCommit
```

Si un participante vota `NO`, o falla antes de que todos confirmen `PreCommit`, el coordinador difunde `ABORT`. Si falla la entrega o la confirmación de `DoCommit`, la respuesta es `IN_DOUBT`: no se inventa un rollback después de que otro participante ya podría haber confirmado.

## Ejecutar

```bash
cd /Users/eduardo/Documents/projects/java/java-modular-monolith-3pc
./gradlew test
./gradlew run
```

En otra terminal:

```bash
curl -i localhost:8081/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"customer-123","amount":100.00}'
```

La respuesta contiene el `transactionId`, el resultado y la traza del protocolo.

Para recorrer las decisiones de fallo, sólo para demo:

```bash
# voto NO de Payments: ambos abortan
curl -i localhost:8081/orders -H 'Content-Type: application/json' -H 'X-Demo-Failure: CAN_COMMIT' -d '{"customerId":"c","amount":1}'

# error antes de completar PreCommit: ambos abortan
curl -i localhost:8081/orders -H 'Content-Type: application/json' -H 'X-Demo-Failure: PRE_COMMIT' -d '{"customerId":"c","amount":1}'

# el coordinador queda en duda tras iniciar DoCommit
curl -i localhost:8081/orders -H 'Content-Type: application/json' -H 'X-Demo-Failure: DO_COMMIT' -d '{"customerId":"c","amount":1}'
```

## Arquitectura

| Módulo | Responsabilidad |
| --- | --- |
| `shared` | Puerto de participante, estados y coordinador 3PC sin dependencias de framework. |
| `orders` | Participante del contexto de pedidos y su estado preparado/confirmado. |
| `payments` | Participante de pagos y los puntos de fallo didácticos. |
| `bootstrap` | Servidor HTTP JDK y composición de módulos. |

Una evolución de producción requeriría logs durables por participante/coordinador, retransmisión, detección de fallos y una especificación formal de timeouts; incluso con ello 3PC depende de supuestos de red que rara vez son aceptables. Para persistencia distribuida real, el proyecto 2PC es la referencia más apropiada de este directorio.
