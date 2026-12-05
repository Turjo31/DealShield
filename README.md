# DealShield

## Run locally

The backend uses a file-based H2 database and a development-only JWT signing
key when no Spring profile is selected. Registration data is stored in
`data/dealshield.mv.db` and survives backend restarts.

From the repository root, start the backend:

The backend targets Java 25. Make sure `JAVA_HOME` points to your JDK 25
installation before running Maven; the Maven wrapper uses `JAVA_HOME`, which
may differ from the Java executable found on `PATH`.

```powershell
.\mvnw.cmd spring-boot:run
```

To run the backend in Docker instead, first package the application, then build
and run the image from the repository root:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress package
docker build -t dealshield:local .
docker run --rm -p 8081:8081 -v dealshield-data:/app/data dealshield:local
```

The named Docker volume keeps the local H2 database between container runs.

In another terminal, start the frontend:

```powershell
Set-Location frontend
npm run dev
```

Open <http://localhost:5173>, register as a customer or business owner, then
sign in with that account. The frontend proxies `/api` requests to
`http://localhost:8081`.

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

The default H2 database and signing key are for local development only. For a
deployed environment, explicitly select a production profile and configure
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, and `DEALSHIELD_JWT_SECRET_BASE64` with
deployment-specific values.

## GitHub CI

GitHub Actions runs the Maven unit and integration tests and builds the
frontend on branch pushes, pull requests to `main`, and manual runs. The
workflow only runs checks; it does not publish or deploy artifacts.
