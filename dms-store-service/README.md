# DMS Store Service

Manages all store locations, delivery zones, and store staff assignments across the DMS platform.

## Port
`8083`

## Responsibilities
- **Zones** — Delivery zone registry (8 seeded zones across KSA cities)
- **Stores** — 400+ store locations with GPS, hours, capacity
- **Staff** — Store manager / staff assignment (cross-reference to Auth Service users)
- **Caching** — Redis cache on stores (10 min TTL) and zones (30 min TTL)
- **Events** — Publishes store.created / store.updated to Kafka

## API Endpoints

### Zones
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/zones` | ADMIN+ | Create zone |
| GET | `/zones` | Any | Search zones |
| GET | `/zones/active` | Any | All active zones (cached) |
| GET | `/zones/{id}` | Any | Get zone by ID |
| GET | `/zones/code/{code}` | Any | Get zone by code |
| PATCH | `/zones/{id}/status` | ADMIN+ | Activate/deactivate |

### Stores
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/stores` | ADMIN+ | Create store |
| GET | `/stores` | Staff+ | Search/filter stores |
| GET | `/stores/nearby` | Any | Find stores near GPS |
| GET | `/stores/{id}` | Any | Get by ID |
| GET | `/stores/code/{code}` | Any | Get by store code |
| PUT | `/stores/{id}` | ADMIN+ | Update store |
| PATCH | `/stores/{id}/status` | ADMIN+ | Change status |

### Staff
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/stores/{id}/staff` | ADMIN+ | Assign user to store |
| DELETE | `/stores/{id}/staff/{userId}` | ADMIN+ | Remove user |
| GET | `/stores/{id}/staff` | Manager+ | List store staff |
| GET | `/stores/my-stores` | Any | My assigned stores |

## Seeded Data
8 zones pre-seeded on startup:
- Riyadh: North, South, East, West
- Jeddah: North, South
- Dammam: Zone 1
- Makkah: Zone 1

## Kafka Topics Published
| Topic | Description |
|---|---|
| `dms.store.events` | store.created, store.updated, store.status.changed |
| `dms.store.notified` | Order notification forwarded to store |

## Caching Strategy
- `stores` cache — 10 min TTL, evicted on any create/update/status change
- `zones` cache — 30 min TTL (zones change rarely)

## Quick Start
```bash
docker-compose up -d
# Service → http://localhost:8083/api/v1
# Swagger → http://localhost:8083/api/v1/swagger-ui.html
```
