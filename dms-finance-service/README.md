# DMS Finance Service

The financial backbone of the DMS platform. Handles COD cash collection, double-entry ledger accounting, driver/vendor payouts, store invoicing, and daily reconciliation.

## Port
`8089`

## Data Model (4 tables)

| Table | Purpose |
|---|---|
| `order_financials` | One row per order — delivery fee, COD, VAT, commission, payout status |
| `ledger_entries` | Immutable double-entry ledger — every money movement |
| `payouts` | Driver and vendor payout batches |
| `invoices` | Weekly delivery fee invoices sent to stores |
| `reconciliation_batches` | Daily reconciliation run summaries |

## Fee Breakdown (per order)

```
delivery_fee        = configured per store (default SAR 15.00)
delivery_fee_vat    = delivery_fee × 15%  (Saudi VAT)
driver_commission   = delivery_fee × 70%  (own driver)
                    = delivery_fee × 100% (vendor driver — full pass-through)
dms_revenue         = delivery_fee - driver_commission
```

All rates are configurable via `application.yml` or per-order via the Kafka event.

## Ledger Account Types

| Account | Movement |
|---|---|
| `STORE_RECEIVABLE` | Delivery fee billed to store |
| `DMS_REVENUE` | DMS's net take after commission |
| `DRIVER_PAYABLE` | Commission owed to own driver |
| `VENDOR_PAYABLE` | Commission owed to vendor |
| `COD_RECEIVABLE` | Cash held by driver, pending remittance |
| `VAT_PAYABLE` | VAT collected from store |
| `SETTLEMENT` | Clearing entry when payout is made |

## API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| GET | `/finance/orders/{id}` | Finance+ | Financial record for an order |
| GET | `/finance/orders` | Finance+ | Search with filters |
| GET | `/finance/summary` | Finance+ | Revenue/COD totals for date range |
| POST | `/finance/orders/{id}/cod` | Finance+ | Record COD cash collection |
| GET | `/finance/orders/{id}/ledger` | Finance+ | Double-entry ledger for an order |
| POST | `/finance/payouts/driver` | Finance+ | Generate driver payout batch |
| GET | `/finance/payouts/driver/{id}` | Finance+ | List driver payouts |
| POST | `/finance/payouts/{id}/approve` | Finance | Approve payout |
| POST | `/finance/payouts/{id}/paid` | Finance | Mark payout paid with bank ref |
| POST | `/finance/invoices/store` | Finance+ | Generate store invoice |
| GET | `/finance/invoices/store/{id}` | Finance+ | List store invoices |
| POST | `/finance/invoices/{id}/paid` | Finance | Mark invoice paid |
| POST | `/finance/reconciliation` | Finance | Trigger manual reconciliation |

## Kafka

### Consumed
| Topic | Trigger |
|---|---|
| `dms.order.status.changed` | Create financial record on `OMS_RECEIVED`; link driver on `DRIVER_ASSIGNED`; auto-confirm non-CASH on `DELIVERED` |

### Published
| Topic | Event |
|---|---|
| `dms.finance.events` | `dms.finance.cod.collected`, `dms.finance.payout.generated`, `dms.finance.reconciliation.completed` |

## Schedulers

| Schedule | Action |
|---|---|
| Daily 01:00 | Reconcile all unreconciled CASH orders — produces variance report |
| Sunday 02:00 | Flag overdue invoices (past due date, still ISSUED → OVERDUE) |
| Sunday 03:00 | Alert on pending payouts older than 7 days |

## COD Flow

```
Order DELIVERED (CASH)
    → driver collects cash from customer
    → Finance ops records collection via POST /finance/orders/{id}/cod
    → CodStatus: PENDING → COLLECTED / PARTIALLY_COLLECTED
    → Daily reconciliation sweeps and balances
    → Weekly payout batch: driver_commission credited to driver
```

## Quick Start

```bash
docker-compose up -d
# Service → http://localhost:8089/api/v1
# Swagger → http://localhost:8089/api/v1/swagger-ui.html
```
