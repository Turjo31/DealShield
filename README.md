# DealShield

## Run locally

The backend uses a file-based H2 database and a development-only JWT signing
key when no Spring profile is selected. Registration data is stored in
`data/dealshield.mv.db` and survives backend restarts.

From the repository root, start the backend:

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

The default H2 database and signing key are for local development only. For a
deployed environment, explicitly select a production profile and configure
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, and `DEALSHIELD_JWT_SECRET_BASE64` with
deployment-specific values.
