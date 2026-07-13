# DMS Dispatch Service

Matches available drivers to orders using a weighted scoring algorithm. Supports three dispatch modes and manages the full offer lifecycle.

## Port
`8086`

## Dispatch Modes

### AUTO
Offers sent to the single best-scored driver. If they reject or timeout, the next best is tried. Max rounds configurable (default 3). Escalates if exhausted.

### BROADCAST
Simultaneously offers to all eligible online drivers in the city. First to accept wins. All others cancelled. Window configurable (default 120s).

### MANUAL
No automatic offers sent. Dispatcher uses `POST /dispatch/{id}/assign` to manually select a driver.

## Scoring Algorithm

```
score = (rating / 5.0)          × 0.4   (ratingWeight)
      + (1 - distance / maxDist) × 0.4   (distanceWeight — closer = higher)
      + (successRate / 100)       × 0.2   (successRateWeight)

HIGH/CRITICAL priority: × 1.2 bonus for drivers with rating ≥ 4.5
```

Weights are configurable in `application.yml` under `app.dispatch.score.*`.

## How It Works

```
Order Service publishes → dms.dispatch.requested
                              ↓
                    Dispatch Service creates DispatchAttempt
                              ↓
              Scores & ranks drivers from Redis cache
                              ↓
            Sends offer → dms.dispatch.offer.sent
                              ↓
                    Driver app receives push notification
                              ↓
         Driver accepts → POST /dispatch/{id}/respond → ACCEPTED
                              ↓
         Dispatch Service publishes → dms.dispatch.assigned
                              ↓
                    Order Service assigns driver
```

## Driver Cache

The `DriverCandidateCache` is a Redis hash (`driver:available:{city}`) populated in real time by consuming `dms.driver.events`. No HTTP call to Driver Service on every dispatch — fully event-driven.

## API Endpoints

| Method | Endpoint | Role | Description |
|---|---|---|---|
| GET | `/dispatch` | Dispatcher+ | Search attempts |
| GET | `/dispatch/{id}` | Dispatcher+ | Attempt detail + offer history |
| POST | `/dispatch/{id}/assign` | Dispatcher+ | Manual driver assignment |
| POST | `/dispatch/{id}/respond` | Driver/Dispatcher | Accept/reject offer |
| POST | `/dispatch/{id}/retry` | Dispatcher+ | Force next round |

## Kafka Topics

### Consumed
| Topic | Purpose |
|---|---|
| `dms.dispatch.requested` | New dispatch job from Order Service |
| `dms.driver.events` | Maintain Redis availability cache |
| `dms.order.status.changed` | CANCELLED orders → cancel dispatch |

### Published
| Topic | Purpose |
|---|---|
| `dms.dispatch.assigned` | Assignment confirmed → Order Service assigns driver |
| `dms.dispatch.offer.sent` | Offer details → Notification Service pushes to driver app |

## Schedulers
- **Every 30s** — expire timed-out offers, trigger next AUTO round
- **Every 10min** — escalate attempts stuck > 30 minutes

## Quick Start
```bash
docker-compose up -d
# Service  → http://localhost:8086/api/v1
# Swagger  → http://localhost:8086/api/v1/swagger-ui.html
```
