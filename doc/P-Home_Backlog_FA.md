# P-Home Backlog

آخرین به‌روزرسانی: ۲۹ دسامبر ۲۰۲۶

این backlog از سند اجرایی، گزارش M0 و وضعیت فعلی پروژه استخراج شده است. وضعیت‌ها منعکس‌کننده اجرای واقعی workspace هستند و جایگزین Jira نیستند.

| ID | فاز | عنوان | وضعیت | اولویت | وابستگی | گام بعدی |
|---|---|---|---|---|---|---|
| PH-BL-001 | M0 | تکمیل Firebase Inventory و شمارش واقعی | Blocked | بحرانی | دسترسی read-only/Export مجاز | تأمین Firestore/Storage/Rules واقعی |
| PH-BL-002 | M0 | تهیه Data Mapping و ERD واقعی | Blocked | بحرانی | PH-BL-001 و Room export واقعی | نگاشت Collectionها و entities به schema هدف |
| PH-BL-003 | M0 | تعیین مفهوم Tenant و نقش‌ها | Blocked | بحرانی | تصمیم مالک محصول | تصویب Tenant، scopes و نقش‌های کسب‌وکار |
| PH-BL-004 | M0 | تعیین واحد پول و قواعد مالی | Blocked | بحرانی | تصمیم مالک مالی | ثبت واحد پول، ledger و قواعد reversal/adjustment |
| PH-BL-005 | M0 | تعیین میزبانی، Backup، RPO/RTO | Blocked | بالا | تصمیم مالک محصول/عملیات | تصویب region، RPO/RTO و محل Backup |
| PH-BL-006 | M0 | تهیه Threat Model و Runbook فاز صفر | In Progress | بالا | Inventory و تصمیم‌های امن | تکمیل Threat Model و rollback/runbook |
| PH-BL-007 | M1 | تکمیل Foundation/CI و observability | In Progress | بالا | M0/M2 تصمیمات پایه | تکمیل CI واقعی و observability |
| PH-BL-008 | M1 | PostgreSQL و محیط‌های dev/test | Done (dev) | بالا | Docker | جداسازی env/test و secrets |
| PH-BL-009 | M1 | ASP.NET Core API foundation | Done | بالا | .NET 10 | اتصال صفحات و قراردادهای API |
| PH-BL-010 | M1 | Health checks و تست‌های پایه | Done | متوسط | API/PostgreSQL | حفظ gate در CI |
| PH-BL-011 | M2 | جدول‌های پایه tenant/user/building و RLS | In Progress | بحرانی | تصمیم tenancy | تکمیل schema و RLS domainهای اصلی |
| PH-BL-012 | M2 | Tenant Context سمت سرور از identity claims | Blocked | بحرانی | M3 auth/identity | جایگزین header dev با claims/membership |
| PH-BL-013 | M2 | RBAC و policyهای scope | Blocked | بحرانی | تعریف نقش‌ها و identity | طراحی/پیاده‌سازی authorization policy |
| PH-BL-014 | M2 | تست منفی Cross-Tenant | In Progress | بحرانی | schema/RLS واقعی | تست API/DB خودکار برای Tenantهای مختلف |
| PH-BL-015 | M3 | اتصال Firebase UID به هویت مرکزی | Blocked | بحرانی | تنظیمات Firebase و Backend | طراحی identity mapping و API |
| PH-BL-016 | M3 | اعتبارسنجی توکن و نشست | Blocked | بحرانی | identity bridge | token validation، refresh/logout و MFA |
| PH-BL-017 | M4 | Export/Transform/Load tooling | Blocked | بحرانی | Inventory، Mapping و مالی | ایجاد ETL قابل rerun |
| PH-BL-018 | M4 | Reconciliation تعداد، روابط و مالی | Blocked | بحرانی | ETL و قواعد مالی | گزارش اختلاف و approval |
| PH-BL-019 | M5 | تبدیل صف Android به Room Outbox پایدار | In Progress | بالا | SDK/build و تست‌ها | تکمیل test/migration validation |
| PH-BL-020 | M5 | Push/Pull/cursor API و sync contract | Blocked | بحرانی | Backend M1/M2 | پیاده‌سازی sync API و Android client |
| PH-BL-021 | M5 | Idempotency، tombstone و conflict policy | Blocked | بحرانی | Sync contract | اعمال policy به عملیات دامنه |
| PH-BL-022 | M5 | تست offline/reconnect/multi-device | Blocked | بالا | Push/Pull و SDK/دستگاه | تست kill app، reconnect و multi-device |
| PH-BL-023 | M6 | اتصال پنل وب به API واقعی | In Progress | بالا | API contracts/auth | جایگزینی seed/localStorage با API |
| PH-BL-024 | M6 | Login/session guard واقعی | Blocked | بحرانی | M3 identity | ورود، refresh، logout و route guard |
| PH-BL-025 | M6 | عملیات واقعی Tenant/Building/Identity/Audit | Blocked | بالا | API/RBAC | CRUD و actionهای مدیریتی |
| PH-BL-026 | M7 | Pilot یک Tenant و cutover plan | Blocked | بحرانی | M4/M5/M6 Gateها | pilot، freeze/delta و rollback |
| PH-BL-027 | M7 | مانیتورینگ و rollback window | Blocked | بالا | observability و runbook | اجرای drill و ثبت evidence |
| PH-BL-028 | M8 | Firebase retirement plan و dependency audit | Blocked | بالا | M7 و نبود وابستگی پنهان | غیرفعال‌سازی تدریجی write/service |
| PH-BL-029 | Cross-cutting | Security/Dependency/DAST/SAST | Blocked | بالا | Foundation و endpoints | اجرای gateهای امنیتی |
| PH-BL-030 | Cross-cutting | Backup/Restore drill | Blocked | بحرانی | PostgreSQL و hosting تصمیم | اجرای restore و ثبت RPO/RTO |

## آیتم‌های استخراج‌شده از تیم برنامه‌نویسی

| ID | منبع تیم | عنوان | وضعیت | اولویت | وابستگی | گام بعدی |
|---|---|---|---|---|---|---|
| PH-BL-031 | Architect | reconciliation یک منبع حقیقت برای سند/implementation/status | In Progress | بحرانی | owner/product | اصلاح اسناد متناقض و تثبیت baseline |
| PH-BL-032 | Architect | Android sync contract baseline | Blocked | بحرانی | M0 inventory | مستندسازی entities/paths/operation/conflict/auth |
| PH-BL-033 | Architect/Backend | Room outbox hardening و migration tests | Blocked | بحرانی | contract baseline | states/backoff/dead-letter/operation IDs/transaction |
| PH-BL-034 | Architect/Backend | sync protocol/API adapter | Blocked | بحرانی | outbox hardening | push/pull/cursor/tombstone/ack/idempotency |
| PH-BL-035 | Backend | transaction-scoped tenant context and pooled connection reset | In Progress | بحرانی | M2 foundation | SET LOCAL و تست reuse connection |
| PH-BL-036 | Backend/Frontend | API OpenAPI/error/correlation conventions | Blocked | بالا | auth/API decisions | استاندارد DTO/Problem Details/OpenAPI |
| PH-BL-037 | Backend | auth/identity/RBAC policy matrix | Blocked | بحرانی | role decisions | Firebase UID mapping/memberships/policies |
| PH-BL-038 | Frontend | API client/session/route guard foundation | Blocked | بحرانی | backend auth/contracts | HttpOnly/BFF/session/401/403/refresh |
| PH-BL-039 | Frontend | shared UI/data architecture | In Progress | بالا | P-Home web | shell/table/form/dialog/toast/loading/error |
| PH-BL-040 | Web/UX | Tenant/Building/Identity/Audit IA and screen specs | In Progress | بالا | role/tenant decisions | screen/detail/action specifications |
| PH-BL-041 | Web/UX | RTL/responsive/accessibility QA | In Progress | بالا | shared UI | desktop/tablet/mobile/keyboard/contrast |
| PH-BL-042 | Market/Product | customer interviews and JTBD/JTSD mapping | Blocked | بالا | access to users | validate tenant/persona/MVP |
| PH-BL-043 | Market/Product | competitor and adjacent product research | Blocked | متوسط | market owner | documented comparison and differentiators |
| PH-BL-044 | Market/Product | pilot tenant profile and success metrics | Blocked | بحرانی | M0 decisions | define pilot profile and metrics |
| PH-BL-045 | Market/Product | pricing and willingness-to-pay interviews | Blocked | بالا | pilot/personas | pricing hypotheses and experiments |
| PH-BL-046 | Cross-team | sync failure/crash/retry/dedup/conflict test matrix | Blocked | بحرانی | sync/outbox/API | kill app/offline/reconnect/multi-device |
| PH-BL-047 | Cross-team | finance command/reconciliation/adjustment policy | Blocked | بحرانی | financial owner rules | append-only ledger/payment/reversal |
| PH-BL-048 | Cross-team | pilot acceptance and cutover/rollback checklist | Blocked | بحرانی | M4/M5/M6 | one-tenant pilot/rollback/restore |

## اولویت اجرای پیشنهادی

1. تکمیل M0: Inventory، نقش‌ها، مالی، میزبانی و مالک تصمیم.
2. تکمیل M2: Tenant Context از identity، RBAC و تست cross-tenant.
3. M3: identity bridge و توکن.
4. M5: sync API/pilot هم‌زمان با آماده شدن داده و migration tooling.
5. M6: اتصال واقعی پنل به API.
6. M4: migration کامل و reconciliation.
7. M7/M8: pilot، cutover و retirement.

## موانع فعلی تاییدشده

- Exportهای واقعی Firebase در workspace تأیید نشده‌اند.
- Jira P-Home به‌عنوان project TC تأیید شده اما connector در دسترس نیست.
- تصمیم‌های Tenant، مالی، میزبانی و مالک پذیرش اختلاف باز است.
- Android SDK/build و Room tests در یک محیط کامل باید دوباره اعتبارسنجی شوند.
- Docker/production environment برای هر release جداگانه تأیید نشده است.
