# DMS Driver Service

Manages drivers, vendors, vehicles, real-time availability, and live GPS location.

## Port
`8085`

## Entities & Tables

| Table | Description |
|---|---|
| `vendors` | Third-party delivery companies |
| `vehicles` | Fleet (DMS-owned + vendor) |
| `drivers` | Own drivers + vendor drivers |
| `driver_location_history` | Persisted GPS ping trail |
| `driver_documents` | License, iqama, insurance scans |

## Driver Types
- **OWN_DRIVER** — employed by DMS, linked to Auth Service user
- **VENDOR_DRIVER** — provided by a contracted vendor

## Availability States
```
OFFLINE → ONLINE → BUSY → ON_BREAK → ONLINE
                 ↘ OFFLINE
```
- Going ONLINE starts a shift (`shift_start_at`)
- Going OFFLINE ends the shift + evicts Redis location key
- SUSPENDED/INACTIVE driver cannot go ONLINE

## Live Location
- **Driver app** calls `PUT /drivers/{id}/location` on every GPS ping
- Location written to **Redis** (TTL = 5 min — driver considered offline after)
- Location also persisted to **PostgreSQL** for audit trail
- Location event published to **`dms.driver.location`** (Tracking Service consumes)
- **90-day weekly purge** cleans old location history

## API Endpoints

### Drivers
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/drivers` | ADMIN+ | Register driver |
| GET | `/drivers` | Dispatcher+ | Search drivers |
| GET | `/drivers/available` | Dispatcher+ | Available for dispatch |
| GET | `/drivers/{id}` | Any | Get by ID |
| GET | `/drivers/code/{code}` | Any | Get by code |
| PUT | `/drivers/{id}` | ADMIN+ | Update profile |
| PATCH | `/drivers/{id}/status` | ADMIN+ | Activate/suspend |
| PATCH | `/drivers/{id}/availability` | Driver/Dispatcher | Set ONLINE/OFFLINE |
| PUT | `/drivers/{id}/location` | Driver | Push GPS ping |
| GET | `/drivers/{id}/location` | Dispatcher+ | Live location |
| POST | `/drivers/{id}/rating` | Dispatcher+ | Submit rating |

### Vendors
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/vendors` | ADMIN+ | Register vendor |
| GET | `/vendors` | Any | Active vendors |
| PATCH | `/vendors/{id}/status` | ADMIN+ | Update status |

### Vehicles
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/vehicles` | ADMIN+ | Register vehicle |
| GET | `/vehicles` | Dispatcher+ | Search vehicles |
| PATCH | `/vehicles/{id}/status` | ADMIN+ | Update status |
| GET | `/vehicles/expiring` | ADMIN+ | Expiring docs |

## Kafka Topics

### Published
| Topic | Description |
|---|---|
| `dms.driver.events` | Driver created, status changed, availability changed |
| `dms.driver.location` | Every GPS ping — Tracking Service consumes for ETA |

### Consumed
| Topic | Description |
|---|---|
| `dms.order.status.changed` | DRIVER_ASSIGNED → mark BUSY; DELIVERED → mark ONLINE |

## Schedulers
- **06:00 daily** — flag drivers with expired license/iqama
- **02:00 Sunday** — purge GPS history older than 90 days

## Quick Start
```bash
docker-compose up -d
# Service  → http://localhost:8085/api/v1
# Swagger  → http://localhost:8085/api/v1/swagger-ui.html
```
