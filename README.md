# Car Spare Parts Inventory & Compatibility Management System

A Java and HTML web application for spare-parts inventory, customer accounts, ordering, and vehicle compatibility. Spring Boot serves the site and API; PostgreSQL persists account, inventory, fitment, and order data.

## Requirements

- Java 17 or newer
- Maven 3.6 or newer
- PostgreSQL running locally, with a database named `sparepart`

## Configure PostgreSQL and the administrator

The app defaults to `jdbc:postgresql://localhost:5432/sparepart` and PostgreSQL's usual `postgres` username. Supply database and administrator passwords through environment variables; credentials are not stored in the repository. Windows user environment variables can be configured persistently so that new terminals inherit them.

In PowerShell, from the project directory, set the database password when prompted and set an administrator email/password for the current terminal:

```powershell
$env:DB_USERNAME = "postgres"
$securePassword = Read-Host "PostgreSQL password" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $securePassword).Password
$env:ADMIN_EMAIL = "admin@example.com"
$adminPassword = Read-Host "New administrator password" -AsSecureString
$env:ADMIN_PASSWORD = [System.Net.NetworkCredential]::new("", $adminPassword).Password
```

Use your PostgreSQL username if it is not `postgres`. To use another host, port, or database, set `DB_URL`, for example `jdbc:postgresql://localhost:5432/sparepart`.

The admin account is created on startup only when both `ADMIN_EMAIL` and `ADMIN_PASSWORD` are configured. The administrator password must contain at least 8 characters; use a strong, unique password, preferably 12 or more characters. Public registration always creates a customer account; it cannot grant administrator access. Use an admin email that is not already registered as a customer: the app deliberately refuses to silently elevate a customer account.

## Run the application

From the project directory:

```powershell
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). Sign in using the configured admin email/password, or create a customer account from the sign-in dialog. The environment variables last only for the current PowerShell session; set them again in a new terminal before restarting the app.

When finished, press **Ctrl+C** in the terminal. To clear the current terminal's configured credentials, run:

```powershell
Remove-Item Env:DB_PASSWORD, Env:ADMIN_PASSWORD, Env:ADMIN_EMAIL, Env:DB_USERNAME -ErrorAction SilentlyContinue
```

## Security and database notes

- Customer passwords are stored as BCrypt hashes. Sessions use HTTP-only session cookies; unsafe API requests require a CSRF token.
- Customer accounts can view the catalog, place orders, and see only their own order history. Admin accounts can manage stock and compatibility, see all customer accounts and orders, and update order statuses.
- The administrator overview includes customer, order, and new-order totals plus recent customer orders. The Customers and All orders navigation items provide account and order management.
- Checkout reserves stock. Cancelling an order restores its stock; completed and cancelled orders are final.
- Changing the configuration from H2 to PostgreSQL does not copy data out of an old H2 database. The PostgreSQL database gets the schema and sample catalog/fitment records on its first run; the old H2 files, if present, remain separate.
- A database password was shared in the chat. Change/rotate it in PostgreSQL before using the database, then enter the replacement at the PowerShell password prompt above. Do not put database or admin passwords in source files or commit them.

## REST API

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | Issue a CSRF token |
| `GET` | `/api/auth/me` | Public | Current account/session |
| `POST` | `/api/auth/register` | Public | Create a customer account |
| `POST` | `/api/auth/login` | Public | Sign in; optional `role` (`CUSTOMER` or `ADMIN`) is checked against the account |
| `POST` | `/api/auth/logout` | Signed in | Sign out (`204 No Content`) |
| `GET` | `/api/parts` | Public | List/search/filter parts |
| `GET` | `/api/compatibility` | Public | Search vehicle fitments |
| `GET` | `/api/orders` | Signed in | Customer's orders or all orders for admin |
| `POST` | `/api/orders` | Signed in | Place an order from `{ "items": [{ "partId": 1, "quantity": 2 }] }` |
| `GET` | `/api/admin/customers` | Admin | List customer accounts |
| `GET` | `/api/admin/summary` | Admin | Customer and order totals |
| `PATCH` | `/api/admin/orders/{id}` | Admin | Update order status |
| `GET` | `/api/dashboard` | Admin | Inventory summary metrics |
| `POST`, `PUT`, `DELETE` | `/api/parts/**` | Admin | Manage parts |
| `POST`, `DELETE` | `/api/compatibility/**` | Admin | Manage fitments |

Part requests use `sku`, `name`, `category`, `brand`, `quantity`, `reorderLevel`, `unitPrice`, `shelfLocation`, and `description`. Fitment requests use `make`, `model`, `yearFrom`, `yearTo`, and `engine`.
