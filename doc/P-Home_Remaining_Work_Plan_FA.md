# P-Home

# برنامه کارهای باقیمانده و وضعیت فعلی

نسخه: ۱.۰  
تاریخ: ۲۸ دسامبر ۲۰۲۶

این سند وضعیت فعلی پروژه را با مراحل سند اجرایی پیاده‌سازی فنی تطبیق می‌دهد. مقصود آن، تعریف کارهای باقی‌مانده و ترتیب پیشنهادی اجرای آن‌هاست؛ مجوز اجرای تغییرات روی محیط واقعی یا داده‌های Firebase محسوب نمی‌شود.

## وضعیت کلی

وضعیت فعلی بیشتر به‌صورت prototype قابل‌اجرای UI و تغییرات جزئی Android است، نه پیاده‌سازی آماده SaaS یا مهاجرت کامل.

| مرحله سند | وضعیت فعلی تقریبی | کارهای باقیمانده اصلی |
|---|---|---|
| M0 Discovery | ناقص | Inventory واقعی Firebase، شمارش و نمونه‌داده، Data Mapping، ERD و تصمیم‌های مالی |
| M1 Foundation | بسیار ناقص | Backend، PostgreSQL، CI/CD، محیط‌ها، Secrets، Logging و Observability |
| M2 Schema & Security | انجام نشده | Schema، tenant isolation، RLS/RBAC و تست‌های Cross-Tenant |
| M3 Identity Bridge | انجام نشده | Firebase UID bridge، اعتبارسنجی توکن، نشست و MFA |
| M4 Data Migration | انجام نشده | Export/ETL، Legacy IDs، Reconciliation و تست‌های مالی |
| M5 Sync Pilot | Android جزئی | Push/Pull API، cursor، idempotency، تعارض و تست واقعی نهایی |
| M6 Web Admin | Prototype UI | اتصال API، احراز هویت، authorization، CRUD و عملیات مدیریتی واقعی |
| M7 Cutover | انجام نشده | Freeze/Delta، مانیتورینگ، rollback و پذیرش |
| M8 Retirement | انجام نشده | حذف تدریجی Firebase و تأیید نبود وابستگی پنهان |

## وضعیت موجود

### Android

- پروژه قابل ویرایش از ZIP در `Android APP/source` استخراج شده است.
- Room Outbox و migration نسخه ۱۴ اضافه شده‌اند.
- صف قدیمی SharedPreferences در مسیر migration به Room منتقل می‌شود.
- build نهایی هنوز تأیید نشده؛ Android SDK در محیط پیدا نشده است.
- Push/Pull API، cursor، قراردادهای conflict و تست واقعی قطع/وصل شبکه باقی است.

### پنل وب

- Next.js جداگانه در پوشه `p-home-web` موجود است.
- build تولیدی موفق بوده و مسیرهای اصلی پاسخ‌دهی موفق داشته‌اند.
- داده‌ها فعلاً static/sample هستند.
- اتصال API، login، session، RBAC، CRUD واقعی و audit سروری وجود ندارد.

### Backend و دیتابیس

- پروژه ASP.NET Core واقعی یا PostgreSQL اجرایی در workspace دیده نمی‌شود.
- tenant context، RLS، migrations، API routes و قراردادهای sync پیاده‌سازی نشده‌اند.

## کارهای باقیمانده بر اساس اولویت

### 1. فاز صفر و Discovery

- دریافت دسترسی read-only و مجوز لازم برای Firebase.
- Export و inventory واقعی Firestore/Storage.
- Room schema export و نمونه دیتابیس محلی بی‌نام‌سازی‌شده.
- تهیه ERD، Data Dictionary و Data Mapping.
- تعیین Tenant، نقش‌ها، واحد پول مرجع و قواعد مالی.
- تعیین مالک پذیرش اختلاف داده و تأیید مالی.
- تعیین منطقه میزبانی، RPO/RTO، محل Backup و مالکان تصمیم.
- تهیه Threat Model، برنامه تست و Runbook.

### 2. Foundation و مخزن

- انتخاب repo strategy و ساختار مستقل Android/Web/Backend.
- ایجاد ASP.NET Core Modular Monolith.
- ایجاد PostgreSQL و محیط‌های dev/test.
- راه‌اندازی CI برای lint/build/test.
- Secrets، observability و health endpoints.
- تعیین قرارداد API و versioning.

### 3. Schema و امنیت

- جدول‌های Platform، Tenant، Building، Identity، Finance، Maintenance، Documents، Audit و Sync.
- tenant_id برای جداول Tenant-owned، indexes و composite foreign keys.
- مصوب‌کردن shared schema + RLS یا گزینه نهایی tenancy.
- tenant context و authorization سمت سرور.
- تست منفی Cross-Tenant برای endpointها.
- ثبت actor، action، target، reason و correlation در audit.

### 4. هویت

- اتصال Firebase UID به هویت مرکزی.
- بررسی issuer، audience، expiry و امضای توکن.
- نقش‌ها و scopeهای Tenant/Building.
- MFA برای حساب‌های ممتاز.
- session refresh/logout و مدیریت نشست.

### 5. Migration داده

- ابزارهای export، transform و load.
- نگهداری Legacy IDs.
- reconciliation تعداد، روابط، مبلغ، پرداخت و مانده.
- راهبرد اختلاف‌ها و توقف پذیرش اختلاف.
- اجرای امن و امکان rerun.

### 6. Sync

- API push/pull و cursor برای Tenant، کاربر و دستگاه.
- Outbox پایدار Room با retry/backoff و بدون حذف بی‌رویه.
- operation_id و client_mutation_id برای idempotency.
- tombstone برای حذف‌ها.
- سیاست conflict جداگانه برای entityهای معمولی، مالی و append-only.
- فرمان دامنه و idempotency برای عملیات مالی به‌جای LWW.
- تست kill app، offline، reconnect و multi-device.

### 7. پنل وب تولیدی

- جایگزینی داده‌های static با API واقعی.
- login و route guards.
- Platform/Tenant/Building administration واقعی.
- Identity & access، plans/subscriptions و audit.
- پشتیبانی محدود و زمان‌دار با reason و approval.
- loading/error/empty states و بهبود accessibility/RTL.

### 8. Cutover و Firebase retirement

- Pilot روی یک Tenant.
- freeze/delta sync.
- مانیتورینگ، rollback window و معیارهای عبور.
- غیرفعال‌سازی تدریجی نوشتن در Firebase.
- آرشیو، reconciliation نهایی و تأیید نبود وابستگی.

## ترتیب پیشنهادی اجرا

1. M0 Discovery و مصوبات فاز صفر.
2. M1 Foundation و قراردادهای Backend/API.
3. M2 Schema/Security؛ توقف تا موفقیت تست‌های Cross-Tenant.
4. M3 Identity Bridge.
5. M5 Sync Pilot به‌صورت هم‌زمان با بررسی M4 در محیط non-production.
6. M6 Web production پس از آماده‌شدن API و authorization.
7. M4 Data Migration کامل و reconciliation مالی.
8. M7 Pilot/Cutover.
9. M8 Retirement پس از دوره پایدارسازی.

## موارد ممنوع یا نیازمند توقف تا تصویب

- مهاجرت یا حذف داده واقعی Firebase.
- تغییر rules/config واقعی Firebase.
- اجرای migration روی محیط production.
- ساخت/حذف حساب، نقش و secret.
- cutover یا غیرفعال‌سازی سرویس ابری.
- اعلام کامل‌بودن سیستم مالی یا M4 بدون تأیید قواعد مالی.

## پیش‌نیازهای شروع فاز صفر

- دسترسی read-only به Firebase Project و فهرست Collectionها/Rules؛ بدون افشای کلید خصوصی یا Secret.
- نسخه پشتیبان Export از Firestore و Storage در صورت استفاده.
- Room schema export و نمونه دیتابیس محلی بی‌نام‌سازی‌شده.
- تأیید نقش‌های کسب‌وکار و مفهوم Tenant.
- تعیین واحد پول مرجع و قواعد مالی/گردش تأیید پرداخت.
- تعیین محل میزبانی، محل نگهداری Backup و بازار جغرافیایی.
- تعیین مالک تصمیم برای پذیرش اختلاف داده و تأیید مالی.

## زمان‌بندی

سند اصلی عمداً در نسخه فعلی زمان و نفر-روز عددی ندارد. تا مشخص شدن حجم واقعی داده، تعداد flowهای Sync، تعداد صفحات و ظرفیت تیم، تخمین اتکاپذیر کل پروژه وجود ندارد. اولین خروجی قابل برنامه‌ریزی، یک برنامه‌بندی فاز صفر Discovery است.
