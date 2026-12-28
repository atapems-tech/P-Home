# P-Home API Foundation

## Local PostgreSQL

From the repository root:

```powershell
docker compose up -d postgres
```

The development database is exposed on `localhost:5432`. The compose password is for local development only.

## Run API

```powershell
cd p-home-api
dotnet run --urls http://localhost:5080
```

## Endpoints

- `/api/v1/info`
- `/health/live`
- `/health/ready`
- OpenAPI document in Development: `/openapi/v1.json`

## Tests

```powershell
cd p-home-api-tests
dotnet test
```

The ready endpoint reports healthy only when PostgreSQL is reachable.

## M2 tenant isolation

Tenant-scoped routes require `X-PHome-Tenant: <tenant UUID>`. The current development middleware is header-based and is not production authorization; production must derive tenant scope from validated identity claims and memberships.

Example:

```powershell
Invoke-RestMethod http://localhost:5080/api/v1/buildings `
  -Headers @{ "X-PHome-Tenant" = "11111111-1111-1111-1111-111111111111" }
```
