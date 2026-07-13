# DMS Order Service

The central hub of the DMS platform. Manages the complete delivery order lifecycle across all 14 statuses.

## Port
`8084`

## How Orders Flow In
Orders are **never created via REST**. They enter exclusively through Kafka:
1. OMS pushes an order to OMS Bridge → `POST /oms-bridge/inbound/order`
2. OMS Bridge publishes to `dms.oms.order.received`
3. **Order Service consumes** this event and creates the `DeliveryOrder`

## Status State Machine
```
OMS_RECEIVED → STORE_NOTIFIED → PACKAGE_READY → READY_TO_DISPATCH
    → DRIVER_ASSIGNED → DRIVER_ACCEPTED → PICKUP_IN_PROGRESS → PICKED_UP
    → IN_TRANSIT → NEAR_DESTINATION → DELIVERED ✓

Failure path:
    IN_TRANSIT / NEAR_DESTINATION → DELIVERY_FAILED
        → RESCHEDULED → DRIVER_ASSIGNED  (retry)
        → RETURNED_TO_STORE ✓
        → DRIVER_ASSIGNED   (immediate retry)

Cancel:   Any non-terminal status → CANCELLED ✓
Terminal: DELIVERED, CANCELLED, RETURNED_TO_STORE
```

## Database Tables
| Table | Purpose |
|---|---|
| `delivery_orders` | Master order record — all fields, full lifecycle |
| `order_status_history` | Immutable audit trail of every status change + GPS |
| `order_items` | Line items snapshot from OMS |

## API Endpoints
| Method | Endpoint | Role | Description |
|---|---|---|---|
| GET | `/orders` | ADMIN+ | Search with filters |
| GET | `/orders/{id}` | Any | Full order detail |
| GET | `/orders/tracking/{code}` | Any | By tracking code |
| GET | `/orders/oms/{omsOrderId}` | ADMIN+ | By OMS ID |
| GET | `/orders/{id}/history` | Any | Full status audit trail |
| PATCH | `/orders/{id}/status` | Staff+ | Update status (validated) |
| PATCH | `/orders/{id}/package-ready` | Store | Package ready for pickup |
| PATCH | `/orders/{id}/assign-driver` | Dispatcher | Assign driver |
| PATCH | `/orders/{id}/cancel` | Dispatcher+ | Cancel order |
| PATCH | `/orders/{id}/reschedule` | Dispatcher+ | Reschedule failed delivery |
| POST | `/orders/{id}/retry` | Dispatcher+ | Retry failed delivery |

## Kafka Topics

### Consumed
| Topic | Purpose |
|---|---|
| `dms.oms.order.received` | Create order from OMS payload |
| `dms.oms.order.cancelled` | Cancel order from OMS |

### Published
| Topic | Purpose |
|---|---|
| `dms.order.status.changed` | Broadcast every status change |
| `dms.oms.callback.send` | OMS Bridge sends HTTP callback to OMS |
| `dms.dispatch.requested` | Driver Service assigns a driver |
| `dms.notification.trigger` | Notification Service sends SMS/push |

## SLA Config
| Order Type | SLA |
|---|---|
| STANDARD | 24 hours |
| EXPRESS | 4 hours |
| SAME_DAY | 8 hours |
| SCHEDULED | 48 hours |

SLA breach is checked every **5 minutes** by the `SlaBreachScheduler`.
Breached orders get `is_sla_breached = true` and trigger a `SLA_BREACHED` notification.

## Quick Start
```bash
docker-compose up -d
# Service  → http://localhost:8084/api/v1
# Swagger  → http://localhost:8084/api/v1/swagger-ui.html
# Kafka UI → http://localhost:8092
```
