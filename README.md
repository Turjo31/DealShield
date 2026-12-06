# DealShield

DealShield helps customers and businesses keep track of payment requests and
the steps taken to complete them. It provides separate accounts for customers,
business owners, and administrators.

## What you can do

- Business owners can send a payment request to a customer's email address,
  even if the customer has not signed up yet.
- Customers can review requests and accept or decline them.
- Business owners can record that a payment was delivered. Customers can then
  record that they released it.
- Customers get an in-app notification when they receive a request. Business
  owners get one when a customer accepts or declines.
- Customers and business owners can update their name and email address, and
  change their password from a separate profile page.
- Administrators can review users, requests, and transactions.

**Payments are simulated.** DealShield does not charge a card, hold or transfer
money, or send email notifications.

## Install and run with Docker

This is the quickest way to try DealShield. Install and start Docker Desktop,
then open PowerShell in the project folder and run:

```powershell
docker compose up --build
```

When the containers have started, open <http://localhost:5173>. To stop the
app, press `Ctrl+C`; you can also run `docker compose down` from the project
folder.

Docker starts the website, its backend, and PostgreSQL for you. Database data
is kept between restarts. For local Docker settings, the database defaults to
`dealshield` for the database name and `dealshield_local` for the password.

## Run without Docker

Install Java 25, Node.js with npm, and PostgreSQL. Make sure PostgreSQL is
running, then create the two databases used by the app and its tests:

```powershell
createdb -U postgres dealshield
createdb -U postgres dealshield_test
```

The local app expects PostgreSQL at `localhost:5432`, with the username
`postgres` and password `postgres`. If your PostgreSQL settings are different,
set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD` before starting the backend.

From the project folder, start the backend:

```powershell
.\mvnw.cmd spring-boot:run
```

In another PowerShell window, start the website:

```powershell
Set-Location frontend
npm install
npm run dev
```

Open <http://localhost:5173> and create a customer or business-owner account.
The website connects to the backend at `http://localhost:8081`.

The tests use the separate `dealshield_test` database and recreate its tables,
so do not use your app database for tests.

## Grafana Cloud metrics scraping

The backend already includes Spring Actuator and Micrometer's Prometheus
registry. To have Grafana Cloud scrape a deployed backend, set these variables
in the backend service's Render environment:

```text
DEALSHIELD_METRICS_SCRAPE_AUTH_ENABLED=true
DEALSHIELD_METRICS_SCRAPE_USERNAME=<unique-scraper-username>
DEALSHIELD_METRICS_SCRAPE_PASSWORD=<long-random-secret>
```

Keep the username and password in Render's environment settings; do not commit
their values. In Grafana Cloud, create a Prometheus scrape job for
`https://<your-backend>.onrender.com/actuator/prometheus` and configure HTTP
Basic authentication with the same credentials. Only the Prometheus endpoint
uses these credentials; the rest of the application keeps its existing JWT
security. The credentials are required when scrape authentication is enabled.

## Administrator account

Administrators cannot sign up through the website. To create a local admin,
set these values before starting the backend. The account is created only if
the configured email is not already registered:

```powershell
$env:DEALSHIELD_ADMIN_EMAIL = Read-Host "Admin email"
$adminPassword = Read-Host -AsSecureString "Admin password"
$env:DEALSHIELD_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new("", $adminPassword).Password
.\mvnw.cmd spring-boot:run
Remove-Item Env:DEALSHIELD_ADMIN_PASSWORD
```

Use a password between 8 and 72 bytes when encoded as UTF-8. Admin dashboard
pages are read-only.

## Deployment note

The default database credentials and signing key are for local development
only. Before deploying, configure the database connection and
`DEALSHIELD_JWT_SECRET_BASE64` with secure values for that environment.
