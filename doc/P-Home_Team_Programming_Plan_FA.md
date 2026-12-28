# P-Home Team Programming Plan

تاریخ: ۲۹ دسامبر ۲۰۲۶

## Team composition

1. Software Architect
2. Web/UX Designer
3. Marketing & Product Specialist
4. Backend Designer/Architect
5. Frontend Designer/Architect

## Basis

این plan از بررسی read-only Android، blueprint، پنل فعلی، backend و backlog فعلی تهیه شده است. هدف، یک تیم/نقشه اجرایی مشترک است؛ یافته‌ها جایگزین واقعیت Firebase، تصمیم مالک یا اجرای production نیستند.

## Main findings

- Android is Kotlin/Jetpack Compose/Room/Firebase and contains substantial sync/repository code.
- Room 14 and `sync_outbox` exist; Android compile succeeded in prior validation, but outbox/upgrade/sync tests need authoritative evidence.
- Web is a functional Next.js prototype, but uses static/localStorage demo data and is not production-authenticated.
- Backend is a foundation rather than production; tenant context, auth and RLS need correction.
- Financial and tenant/business decisions remain open.
- Blueprint and repository status have drift; there must be one reconciled plan baseline.

## Recommended order

### Phase A - Reconcile and decide

1. Reconcile blueprint/implementation/status documents.
2. Complete Firebase/Room data inventory and mapping.
3. Approve tenant model, roles/scopes and financial rules.
4. Define MVP pilot tenant and success metrics.
5. Confirm hosting, RPO/RTO and Backup ownership.

### Phase B - Security foundation

1. Replace header-based tenant selection with claims/membership-derived scope.
2. Fix transaction-scoped tenant setting and pooled connection behavior.
3. Complete RLS/constraints for tenant-owned tables.
4. Implement auth, external identity mapping and RBAC policy matrix.
5. Add cross-tenant negative tests.

### Phase C - Contracts and sync

1. Create versioned API/OpenAPI/error/correlation contracts.
2. Baseline Android sync paths and operation semantics.
3. Harden Room outbox states, retry/backoff/dead-letter, operation and idempotency fields.
4. Build batch push/pull, acknowledgements, cursors and tombstones.
5. Add sync/crash/retry/dedup/conflict tests.

### Phase D - MVP domains

1. Platform/Tenant/Building/Unit/Identity APIs and web pages.
2. Manager/resident/technician Android workflows for the pilot.
3. Maintenance/community/document slices only after core pilot is stable.
4. Finance last, with append-only ledger/reversal/payment reconciliation.

### Phase E - Pilot and cutover

1. Run one-tenant pilot.
2. Execute financial and operational reconciliation.
3. Run rollback/restore drills and monitoring.
4. Freeze/delta migration and cutover.
5. Retire Firebase domain-by-domain after acceptance.

## Workstreams

| Workstream | Lead | Primary deliverables |
|---|---|---|
| Architecture/contracts | Software Architect | Reconciled architecture, ADRs, API/sync contracts, migration sequence |
| Product/market | Marketing & Product | Personas, pilot profile, MVP, pricing hypotheses, success metrics |
| Web UX | Web/UX Designer | IA, screens, components, RTL/responsive/accessibility QA |
| Backend | Backend Designer/Architect | API, identity/RBAC, tenant/RLS, modules, sync, observability |
| Frontend | Frontend Designer/Architect | API integration, auth/RBAC shell, shared UI, CRUD/audit, tests |
| Android | Software Architect + team | Sync contract/outbox/API adapter, offline/conflict/tests |

## Sprint slice candidates

1. **Slice 1:** reconcile source-of-truth documents and M0 decision register.
2. **Slice 2:** tenant claims/membership context and RLS negative tests.
3. **Slice 3:** identity/RBAC policy matrix and backend auth foundation.
4. **Slice 4:** API/OpenAPI/error/correlation conventions.
5. **Slice 5:** Android sync contract and Room outbox hardening.
6. **Slice 6:** web shared shell/data-table/auth integration foundation.
7. **Slice 7:** one pilot tenant and building/unit workflow.
8. **Slice 8:** maintenance/community pilot slice.
9. **Slice 9:** finance commands/reconciliation.
10. **Slice 10:** cutover/rollback/restore and Firebase retirement.

## Backlog ownership

- P0 items: Architect/Backend/Identity/Security.
- Web/Frontend P0 items: Frontend lead with UX and Backend approval.
- Market/product items: Marketing/Product lead; hypotheses require interviews/data.
- Android sync: Architect and Android/backend leads.
- QA/security/cutover: appropriate leads plus independent negative tests.

## Key acceptance gates

- No cross-tenant access in API or DB negative tests.
- No silent offline operation loss or duplicate financial effect.
- Pilot workflows are usable and reconciled.
- Web production authorization is server-enforced.
- Backup/restore and rollback evidence exists.
- Firebase retirement occurs only per approved domain.
