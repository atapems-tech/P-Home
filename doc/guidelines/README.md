# P-Home Development Guideline

This repository uses a concise P-Home-specific working guideline. PEMS Jira, PEMS backlog, PEMS module guards and PEMS-only architecture are not active in P-Home.

## 1. Project boundaries

- Android: `Android APP/source`
- Web: `p-home-web`
- API: `p-home-api`
- API tests: `p-home-api-tests`
- PostgreSQL development: Docker Compose
- Documentation: `doc/`

Keep changes isolated to the relevant area unless the task explicitly requires integration.

## 2. Jira routing

When P-Home is selected:

- use P-Home Jira only;
- never substitute PEMS Jira;
- P-Home Jira URL: `https://atapems.atlassian.net`;
- P-Home Jira project: `TC`;
- if the connector cannot access P-Home `TC`, report the blocker instead of switching projects.

## 3. Before changing code

1. Read the task and directly related P-Home files.
2. Find existing components/helpers/services before adding new ones.
3. Prefer the smallest reusable change.
4. Do not add a page-, module-, service- or handler-specific implementation when a generic reusable input exists.
5. Do not change production Firebase, production PostgreSQL, secrets or infrastructure without explicit approval.

## 4. Engineering defaults

- Reuse established patterns and project naming.
- Keep methods small and avoid unnecessary abstractions.
- Preserve existing behavior.
- Use types and existing validation/error patterns.
- Database changes must be migrations or explicitly approved dev setup changes.
- Secrets stay outside source control.
- No external CDN or runtime telemetry in the offline P-Home product.

## 5. Android

- Primary environment: VS Code/Gradle CLI.
- Android Studio is optional.
- Use existing Room entities, DAOs and sync code.
- Reuse the offline queue migration and test queue behavior.
- Validate with:
  - `gradlew.bat :app:compileDebugKotlin`
  - relevant unit tests when runnable.

## 6. Web

- Use the existing Next.js structure and reusable components.
- Keep Persian/RTL and responsive behavior.
- Do not treat localStorage or static seed data as production authentication or authorization.
- Backend authorization must remain server-side.
- Validate with:
  - `npm run lint`
  - `npm run build`

## 7. API

- Use ASP.NET Core patterns already in `p-home-api`.
- Tenant scope must come from validated identity/membership in production.
- Do not trust a client-supplied tenant header for authorization.
- Keep `/health/live` independent of dependencies and `/health/ready` dependency-aware.
- Validate with:
  - `dotnet build`
  - `dotnet test`

## 8. PostgreSQL and tenant isolation

- Use migrations for schema changes.
- Tenant-owned data must have enforced tenant scope.
- RLS or equivalent server-side isolation requires tests proving one tenant cannot access another tenant's rows.
- Dev credentials are not production credentials.

## 9. QA and completion

A change is complete when:

- the smallest relevant build/test/lint passes or each unavailable check is named;
- directly related behavior is verified;
- tenant/security changes include negative isolation tests;
- directly related docs are updated;
- no secret or real export is added to source control.

## 10. GitHub

- Repository: `atapems-tech/P-Home`
- Stage specific files, not everything.
- Do not commit `node_modules`, build output, SDK-local settings, real exports or credentials.
