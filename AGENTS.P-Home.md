# P-Home project adaptation

This repository uses the PEMS development guideline as a baseline. The source guideline was adapted to P-Home naming and configuration.

## P-Home stack

- Android app: Kotlin/Jetpack Compose/Room under `Android APP/source`
- Web admin: Next.js/TypeScript under `p-home-web`
- Backend: ASP.NET Core under `p-home-api`
- PostgreSQL development: Docker Compose in `docker-compose.yml`
- Guideline: `doc/guidelines/`

## Adaptation rule

PEMS-specific Jira, backlog, PEMS-specific module, engine, component-library and CLI/skill references are baseline references unless the corresponding P-Home implementation exists. Do not run or claim PEMS-only tools. P-Home work should use the available local commands:

- Android: `gradlew.bat` and Android SDK command-line tools
- Web: `npm run build`, `npm run dev`, `npm run lint`
- API: `dotnet build`, `dotnet test`, `dotnet run`
- PostgreSQL: `docker compose up -d postgres`

The P-Home owner has not approved PEMS-only Jira assignment, PEMS module tooling or P-Home module-as-data architecture by copying this guideline. Those items require separate P-Home decisions.
