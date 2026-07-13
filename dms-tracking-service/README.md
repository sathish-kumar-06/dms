# DMS Tracking Service

Real-time order tracking with live driver location, ETA calculation, customer-facing timeline, and WebSocket push.

## Port
`8087`

## Architecture

```
dms.order.status.changed  ──► OrderStatusConsumer  ──► upsert snapshot + append timeline event
dms.driver.location       ──► DriverLocationConsumer ──► update snapshot + recalc ETA + WS push
```

### Two-layer read path
```
Client request
      │
      ▼
Redis (TrackingSnapshotCache)  ── hit ──► return <1ms
      │ miss
      ▼
PostgreSQL (order_tracking_snapshots)
```

## Data Model

### order_tracking_snapshots (1 row per order)
Live mutable state: current status, driver location, ETA, milestone timestamps.
Stored in both Redis (TTL 10 min) and PostgreSQL.

### tracking_events (append-only)
Every status change + every GPS ping. Filtered for the customer-facing timeline
(location pings are stored but excluded from the `/timeline` endpoint).

## ETA Calculation

Two-phase navigation:

| Order Status | Driver navigates to |
|---|---|
| DRIVER_ASSIGNED → PICKUP_IN_PROGRESS | **Store** |
| PICKED_UP → NEAR_DESTINATION | **Customer destination** |

Formula: `ETA = ceil(haversine_distance / speed_kmh × 60)`

Speed used in priority order:
1. Driver's reported GPS speed (if 5–120 km/h)
2. Configurable urban average (default 30 km/h)

## API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| GET | `/public/track/{code}` | None | Public customer tracking page |
| GET | `/tracking/orders/{id}` | Any | Snapshot by order ID |
| GET | `/tracking/code/{code}` | Any | Snapshot by tracking code |
| GET | `/tracking/orders/{id}/timeline` | Any | Status change timeline |
| GET | `/tracking/orders/{id}/route` | Dispatcher+ | Last N GPS pings for map polyline |

## WebSocket (STOMP over SockJS)

Connect: `ws://host:8087/api/v1/ws/tracking`

| Subscribe to | Receives | When |
|---|---|---|
| `/topic/tracking/{orderId}/status` | Full `TrackingResponse` | Every order status change |
| `/topic/tracking/{orderId}/location` | `{lat, lon, speed, heading, etaMinutes, ...}` | Every GPS ping |

**JavaScript example:**
```javascript
const client = Stomp.over(new SockJS('/api/v1/ws/tracking'));
client.connect({}, () => {
    client.subscribe(`/topic/tracking/${orderId}/location`, msg => {
        const loc = JSON.parse(msg.body);
        updateDriverMarker(loc.latitude, loc.longitude);
        updateEta(loc.etaMinutes);
    });
});
```

## Kafka Topics

### Consumed
| Topic | Purpose |
|---|---|
| `dms.order.status.changed` | Build/update tracking snapshot |
| `dms.driver.location` | Update driver GPS + recalculate ETA |

### Published
| Topic | Purpose |
|---|---|
| `dms.tracking.events` | ETA changes — consumed by Notification Service |

## Scheduler
- **Every Sunday 03:00** — purge tracking events older than 90 days

## Quick Start
```bash
docker-compose up -d
# REST API  → http://localhost:8087/api/v1
# Swagger   → http://localhost:8087/api/v1/swagger-ui.html
# WebSocket → ws://localhost:8087/api/v1/ws/tracking
```
