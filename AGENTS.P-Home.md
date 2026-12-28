# P-Home Project Routing

## Repository

- GitHub: `atapems-tech/P-Home`
- Local root: P-Home workspace
- Guidelines: `doc/guidelines/`

## Jira

When P-Home is selected:

- use P-Home Jira only;
- never substitute PEMS Jira;
- P-Home Jira URL: `https://atapems.atlassian.net`;
- P-Home Jira project: `TC`;
- P-Home Jira cloudId: use the Jira integration if needed; do not guess from PEMS.

When P-Home Jira routing is needed, use project `TC`. If the Jira connector cannot access this project or the URL/project differs, report the blocker instead of switching to PEMS Jira.

## Stack and commands

| Area | Location | Validation |
|---|---|---|
| Android | `Android APP/source` | `gradlew.bat :app:compileDebugKotlin` |
| Web | `p-home-web` | `npm run build` |
| API | `p-home-api` | `dotnet build` |
| API tests | `p-home-api-tests` | `dotnet test` |
| PostgreSQL | Docker Compose | `docker compose up -d postgres` |

PEMS-specific Jira, backlog, module guards, PEMS architecture and PEMS-only tools are not active for P-Home.
