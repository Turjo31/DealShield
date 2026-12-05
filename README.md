# DealShield

## Run with Docker

Start Docker Desktop, then run this from the repository root:

```powershell
docker compose up --build
```

Open <http://localhost:5173>. Compose starts PostgreSQL, the Spring Boot API,
and the React frontend. The PostgreSQL data is kept in a named volume when the
containers stop. Local Docker defaults are `dealshield` / `dealshield_local`;
override them with `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_DB` in a
local `.env` file if needed. `.env` is ignored by Git.

Stop the containers with `docker compose down`.

## Run locally

The backend uses PostgreSQL and a development-only JWT signing key when no
Spring profile is selected. Create a PostgreSQL database named `dealshield`
and make sure the PostgreSQL server is running. The local profile defaults to
`localhost:5432`, user `postgres`, and password `postgres`; override these
values with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD` if your PostgreSQL setup differs.

With PostgreSQL command-line tools installed and available on `PATH`, create
the application database in PowerShell:

```powershell
createdb -U postgres dealshield
```

From the repository root, start the backend:

The backend targets Java 25. Make sure `JAVA_HOME` points to your JDK 25
installation before running Maven; the Maven wrapper uses `JAVA_HOME`, which
may differ from the Java executable found on `PATH`.

```powershell
.\mvnw.cmd spring-boot:run
```

In another terminal, start the frontend:

```powershell
Set-Location frontend
npm run dev
```

Open <http://localhost:5173>, register as a customer or business owner, then
sign in with that account. The frontend proxies `/api` requests to
`http://localhost:8081`.

The backend integration tests use a separate PostgreSQL database named
`dealshield_test` and recreate its schema. Create that database before running
the tests, or set `DEALSHIELD_TEST_DATASOURCE_URL`,
`DEALSHIELD_TEST_DATASOURCE_USERNAME`, and
`DEALSHIELD_TEST_DATASOURCE_PASSWORD` to point to a dedicated test database.
Create the default test database with `createdb -U postgres dealshield_test`.

Business owners can create payment requests by customer email, including before
the customer registers; the request is attached when a matching customer account
is created. Customers can accept requests, and business owners can mark
simulated payments delivered before the customer records a simulated release.
The local profile uses a sandbox gateway only: these actions do not charge a
payment method, hold funds, or send email notifications.

To provision a local administrator, set both environment variables before
starting the backend. The account is created only when the configured email
does not already exist, and administrator accounts cannot be created through
public registration. In PowerShell:

```powershell
$env:DEALSHIELD_ADMIN_EMAIL = Read-Host "Admin email"
$adminPassword = Read-Host -AsSecureString "Admin password"
$env:DEALSHIELD_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new("", $adminPassword).Password
.\mvnw.cmd spring-boot:run
Remove-Item Env:DEALSHIELD_ADMIN_PASSWORD
```

Use an 8-72-byte UTF-8 password. After signing in, administrators can review
users, payment requests, and transactions from the admin dashboard; these
views are read-only.

The default PostgreSQL connection and signing key are for local development
only. For a deployed environment, explicitly select a production profile and
configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, and `DEALSHIELD_JWT_SECRET_BASE64` with
deployment-specific values.
