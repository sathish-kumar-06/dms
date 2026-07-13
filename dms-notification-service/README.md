# DMS Notification Service

Multi-channel notification delivery (SMS, Push, Email) with bilingual templates, recipient preferences, de-duplication, and exponential back-off retry.

## Port
`8088`

## Channels

| Channel | Provider (dev) | Provider (prod) | When used |
|---------|---------------|-----------------|-----------|
| SMS  | Stub (log only) | Twilio / Unifonic | Every customer status milestone |
| PUSH | Stub (log only) | Firebase FCM | Every status + driver offers |
| EMAIL | Stub / Spring Mail | SMTP (Gmail, SES) | Key milestones only (confirmed, picked up, delivered) |
| IN_APP | — | Extend as needed | Reserved |

Switch providers via env vars: `SMS_PROVIDER=twilio`, `PUSH_PROVIDER=fcm`.

## Template Engine

All message templates live in `NotificationTemplateEngine` — Arabic + English per event.

**Template keys:**
`ORDER_CONFIRMED` · `DRIVER_ASSIGNED` · `PICKED_UP` · `IN_TRANSIT` · `NEAR_DESTINATION` · `DELIVERED` · `DELIVERY_FAILED` · `ORDER_CANCELLED` · `DRIVER_OFFER` · `PACKAGE_READY_CONFIRM` · `DRIVER_EN_ROUTE_TO_STORE`

Variables injected with `{{trackingCode}}`, `{{etaMinutes}}`, `{{city}}`, etc.

## De-duplication

Before sending, a `dedup_key` (`channel:trigger:recipientId:status:trackingCode`) is checked against logs within the configurable window (default 60s). Duplicates are silently skipped — no double-SMS on repeated Kafka events.

## Retry Logic

Failed notifications are retried with **exponential back-off**:
- Attempt 1 fails → retry in 30s
- Attempt 2 fails → retry in 60s
- Attempt 3 fails → retry in 120s → mark permanently FAILED (no more retries)

Retry scheduler runs every 30 seconds.

## Kafka Topics Consumed

| Topic | Trigger |
|---|---|
| `dms.order.status.changed` | Customer milestone notifications |
| `dms.dispatch.offer.sent` | Driver offer push/SMS |
| `dms.notification.trigger` | Generic trigger from any service |

## API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| GET | `/notifications` | Admin | Search logs by status/channel/order |
| GET | `/notifications/orders/{id}` | Dispatcher+ | All notifications for an order |
| POST | `/notifications/send` | Admin | Manual send with template |
| POST | `/notifications/retry` | Admin | Force immediate retry |
| PUT | `/notifications/preferences` | Customer | Update channel opt-ins & FCM token |
| PUT | `/notifications/driver/fcm-token` | Driver | Register push token |

## Preference Management

Customers and drivers control their notifications via `notification_preferences`:
- Per-channel opt-out: SMS, email, push
- Per-event opt-out: order updates, eta updates, driver updates
- Language preference: `ar` (default) or `en`

## Scheduler

- **Every 30s** — retry FAILED notifications due for retry
- **Every Sunday 02:00** — purge logs older than 90 days

## Quick Start

```bash
docker-compose up -d
# Service → http://localhost:8088/api/v1
# Swagger → http://localhost:8088/api/v1/swagger-ui.html
```

To test with real SMS in dev, set:
```
SMS_PROVIDER=twilio
TWILIO_SID=ACxxxxxxxx
TWILIO_TOKEN=xxxxxxxx
TWILIO_FROM=+1xxxxxxxxxx
```
