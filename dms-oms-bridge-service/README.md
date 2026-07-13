# DMS OMS Bridge Service

The integration gateway between the OMS (Order Management System) and DMS.
Handles all inbound order intake and all outbound status callbacks.

## Responsibilities
- **Inbound**: Receive orders + invoices from OMS via REST (API key protected)
- **Deduplication**: Idempotent — duplicate `omsOrderId` returns existing record
- **Kafka publishing**: Publishes `dms.oms.order.received` for Order Service to consume
- **Outbound callbacks**: HTTP POST status updates back to OMS as order progresses
- **Retry engine**: Exponential backoff (10s → 20s → 40s → 80s → 160s, cap 300s)
- **Scheduler**: Polls every 60s for pending retries

## Port
`8082`

## API Endpoints

### Inbound (called BY OMS — secured by X-Api-Key)
| Method | Endpoint | Description |
|---|---|---|
| POST | `/oms-bridge/inbound/order` | New order from OMS |
| POST | `/oms-bridge/inbound/order/cancel` | Cancel order |

### Outbound (called BY internal DMS team — secured by JWT)
| Method | Endpoint | Role | Description |
|---|---|---|---|
| GET | `/oms-bridge/outbound/callbacks/pending` | ADMIN+ | Undelivered callbacks |
| GET | `/oms-bridge/outbound/callbacks/logs?omsOrderId=` | ADMIN+ | Full history |
| POST | `/oms-bridge/outbound/callbacks/{id}/retry` | ADMIN+ | Manual retry |

## Kafka Topics Published
| Topic | Partitions | Retention | Description |
|---|---|---|---|
| `dms.oms.order.received` | 20 | 7 days | New order from OMS |
| `dms.oms.order.cancelled` | 10 | 7 days | OMS cancellation |
| `dms.oms.order.updated` | 10 | 7 days | OMS order update |
| `dms.oms.callback.send` | 20 | 30 days | Status callback trigger |
| `dms.oms.callback.failed` | 10 | 30 days | Callback failure alert |
| `dms.store.notified` | 20 | 7 days | Store notification |

## Kafka Topics Consumed
| Topic | Description |
|---|---|
| `dms.oms.callback.send` | Consumed by itself to send HTTP callbacks to OMS |

## Callback Retry Strategy
Exponential backoff with jitter cap:
```
Attempt 1: immediate
Attempt 2: +10s
Attempt 3: +20s
Attempt 4: +40s
Attempt 5: +80s  (160s cap applied)
After 5 attempts: EXHAUSTED — alert raised, manual retry via API
```

## Security
- **Inbound endpoints**: `X-Api-Key` header (shared secret with OMS)
- **Internal endpoints**: `Authorization: Bearer <JWT>` (from Auth Service)

## Quick Start
```bash
docker-compose up -d
# Service  → http://localhost:8082/api/v1
# Swagger  → http://localhost:8082/api/v1/swagger-ui.html
# Kafka UI → http://localhost:8091
```

## Environment Variables
| Variable | Description |
|---|---|
| `OMS_BASE_URL` | OMS server base URL |
| `OMS_API_KEY` | Shared API key for OMS ↔ DMS auth |
| `JWT_SECRET` | Same secret as Auth Service |
| `KAFKA_SERVERS` | Kafka bootstrap servers |
| `DB_HOST` / `DB_NAME` | PostgreSQL connection |
