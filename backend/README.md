# QuickBill Backend

A Point-of-Sale (POS), inventory, and billing backend built with **Java 21**, **Spring Boot 4**, **MySQL**, and **Redis**.

## Architecture & Engineering Highlights

```mermaid
flowchart LR
    Client["POS / Client"] --> Security["JWT Auth + RBAC Filter"]
    Security --> Controllers["REST Controllers"]
    Controllers --> Services["Transactional Services"]
    Services --> MySQL["MySQL (Pessimistic + Optimistic Locking)"]
    Services --> Redis["Redis (Barcode Cache + Alert Dedup)"]
    Scheduler["Low-Stock Scheduler (Cron)"] --> AlertSvc["LowStockAlertService"]
    AlertSvc --> MySQL
    AlertSvc --> Redis
    AlertSvc --> Mail["SMTP Email Alerts"]
```

- **Concurrency-Safe Checkout (`@Transactional` + Row Locking):**
  - `BillService.createBill` aggregates duplicate line items, sorts product IDs deterministically to prevent deadlocks, and acquires `PESSIMISTIC_WRITE` row locks via `ProductRepository.findAllByIdInForUpdate` (paired with `@Version` optimistic locking on `Product`).
  - Historical prices (`unitPrice`, `unitPurchasePrice`) and product names are snapshotted onto `BillItem` so catalog edits never corrupt past invoices or profit analytics.
- **Redis Cache-Aside & Alert Deduplication:**
  - `ProductCacheService` caches active barcode lookups with a 1-hour TTL and invalidates cache entries on product updates, deactivations, bill checkouts, and bill cancellations.
  - `LowStockScheduler` + `RedisAlertService` deduplicate low-stock email notifications using TTL-backed Redis keys and automatically clear alerts when stock is replenished or a bill is cancelled.
- **Role-Based JWT Security:**
  - Stateless HS256 JWT authentication (`ADMIN`, `CASHIER`).
  - Cashiers can browse inventory and create/view their own bills; Admins manage users, catalog, bill cancellations, and sales/profit summaries.
- **Consistent Error Handling:**
  - `GlobalExceptionHandler` returns structured `ErrorResponse` payloads across validation (`400`), auth (`401`/`403`), missing resource (`404`), and stock/uniqueness conflicts (`409`).

## API Overview

| Module | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| **Auth** | `POST /api/auth/login` | Public | Authenticate active user & issue JWT |
| **Users** | `POST /api/users` | `ADMIN` | Create admin or cashier account |
| | `GET /api/users`, `GET /api/users/{id}`, `DELETE /api/users/{id}` | `ADMIN` | List, inspect, or deactivate users |
| **Categories** | `GET /api/categories`, `GET /api/categories/{id}` | Authenticated | List/fetch active categories |
| | `POST`, `PUT`, `DELETE /api/categories/**` | `ADMIN` | Manage categories |
| **Products** | `GET /api/products`, `GET /api/products/{id}` | Authenticated | Paginated list & lookup |
| | `GET /api/products/barcode/{barcode}` | Authenticated | Redis-cached barcode lookup |
| | `GET /api/products/search?name=...`, `GET /api/products/low-stock` | Authenticated | Search & low-stock list |
| | `POST`, `PUT`, `DELETE /api/products/**` | `ADMIN` | Manage products & invalidate caches |
| **Billing** | `POST /api/bills` | `ADMIN`, `CASHIER` | Transactional checkout & stock deduction |
| | `GET /api/bills`, `GET /api/bills/{id}`, `GET /api/bills/number/{billNumber}` | `ADMIN`, `CASHIER` | View bills (cashiers see their own) |
| | `POST /api/bills/{id}/cancel` | `ADMIN` | Cancel bill & restore product stock |
| | `GET /api/bills/summary?from=YYYY-MM-DD&to=YYYY-MM-DD` | `ADMIN` | Revenue, tax, discount, profit & top products |

## Running with Docker

1. Copy `.env.example` to `.env` and update secrets.
2. Start MySQL, Redis, and the Spring Boot backend:
   ```bash
   docker compose up --build
   ```

## Running Tests

The test suite uses an in-memory H2 database (`test` profile) and mocks external SMTP/Redis dependencies:

```bash
./mvnw test
```

