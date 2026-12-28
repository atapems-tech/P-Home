# P-Home - Agent Instructions

Read [AGENTS.P-Home.md](AGENTS.P-Home.md) and [doc/guidelines/README.md](doc/guidelines/README.md) before changing P-Home.

## Project routing

- P-Home workspace/repository: use P-Home GitHub and P-Home Jira only.
- PEMS workspace/repository: use PEMS settings only.
- Never substitute PEMS Jira settings for P-Home.
- P-Home Jira: `https://atapems.atlassian.net`, project `TC`.
- If the Jira connector cannot access P-Home project `TC`, report the blocker; do not guess or switch to PEMS Jira.

## Stack

- Android: `Android APP/source`, Kotlin/Jetpack Compose/Room
- Web: `p-home-web`, Next.js/TypeScript
- API: `p-home-api`, ASP.NET Core
- PostgreSQL: Docker Compose in `docker-compose.yml`

## Working rules

1. Inspect existing code before editing; prefer reuse.
2. Keep Android, Web and API changes isolated unless the task requires integration.
3. Do not add PEMS-specific Jira, backlog, module-guard or PEMS architecture tooling.
4. Do not change real Firebase, production database, secrets or infrastructure unless explicitly requested and approved.
5. Run the smallest relevant build/test/lint after changes.
6. Update directly related documentation.

## Local validation

- Android: `gradlew.bat :app:compileDebugKotlin`
- Web: `npm run build`
- API: `dotnet build`, `dotnet test`
- PostgreSQL: `docker compose up -d postgres`
