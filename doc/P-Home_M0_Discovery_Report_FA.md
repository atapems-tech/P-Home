# P-Home

# گزارش مرحله M0 - Discovery

نسخه: ۱.۰  
تاریخ: ۲۸ دسامبر ۲۰۲۶

## هدف

جمع‌آوری Data Inventory، Data Mapping اولیه، وابستگی‌های واقعی در کد، محدودیت‌های قابل مشاهده و مواردی که به دسترسی خارجی نیاز دارند؛ بدون تغییر Firebase، داده واقعی، دیتابیس یا تنظیمات محیطی.

## خلاصه وضعیت

- وضعیت مرحله M0: **جزئی / مسدود برای تکمیل نهایی**
- ممیزی فقط‌خواندنی از workspace انجام شده است.
- snapshot read-only واقعی از Firestore REST ساخته شد؛ ۲ root collection و ۵ document ثبت شدند.
- Rules deployed برای named database دریافت و استخراج شد.
- Export رسمی GCS به دلیل billing غیرفعال در دسترس نیست.
- دسترسی read-only به پروژه Firebase و named database برقرار است؛ Export رسمی GCS/complete Storage inventory هنوز در دسترس نیست و نمونه Room device/Data واقعی تأیید نشده است.
- هیچ Export واقعی Room در مسیر منبع مشاهده نشد.
- Android SDK در محیط فعلی تنظیم نشده و build برنامه نهایی تأیید نشده است.

## یافته‌های قابل مشاهده

### Inventory ایستا تکمیلی

- Room schema export نسخه ۱۴ در workspace موجود است: `app/schemas/com.example.data.database.AppDatabase/14.json`.
- Schema Room شامل ۲۰ table است: building_config، buildings، units، charge_rules، financial_periods، expenses، payment_receipts، maintenance_tickets، announcements، audit_logs، resident_cache، visitor_logs، repair_orders، technicians، technician_notifications، managers، scheduled_services، service_offers، technician_live_locations و sync_outbox.
- Export موجود نشان‌دهنده ساختار schema compile‌شده پروژه است، نه نمونه داده live و جایگزین Firebase Export نیست.
- تطبیق پیشنهادی اولیه:
  - Building / buildings و building_config
  - BuildingUnit / units
  - BuildingResidentInfo / resident_cache
  - VisitorLog / visitor_logs
  - Expense / expenses
  - PaymentReceipt / payment_receipts
  - MaintenanceTicket / maintenance_tickets
  - Announcement / announcements
  - RepairOrder / repair_orders
  - Technician / technicians
  - ChargeRule / charge_rules
  - FinancialPeriod / financial_periods
  - TechnicianNotification / technician_notifications
  - ScheduledService / scheduled_services
  - ServiceOffer / service_offers
  - sync_outbox یک entity اختصاصی صف است و مستقیم با blueprint اصلی تطابق ندارد.
- Entityهای ManagerProfile، ResidentProfile، ManagerRecord، ResidentRecord، BuildingManager، BuildingInvite و BuildingJoinRequest در blueprint دیده می‌شوند؛ تطبیق نهایی هر کدام با table Room باید با کد و Export واقعی تأیید شود.
- `firebase-blueprint.json` شامل ۲۲ Entity پیشنهادی است: Building, BuildingUnit, BuildingResidentInfo, VisitorLog, Expense, PaymentReceipt, MaintenanceTicket, Announcement, ManagerProfile, ResidentProfile, ManagerRecord, ResidentRecord, RepairOrder, Technician, BuildingManager, ChargeRule, FinancialPeriod, TechnicianNotification, ScheduledService, ServiceOffer, BuildingInvite و BuildingJoinRequest.
- `firestore.rules` از منبع موجود شامل ۳۹ match path است؛ این فهرست جایگزین Rules deployed پروژه نیست و تطابق آن با پروژه واقعی تأیید نشده است.
- مسیرهای اصلی Rules منبع شامل buildings و subcollectionهایی برای units/residents/visitor_logs/expenses/payments/tickets/announcements/repair_orders/technicians/managers/charge_rules/financial_periods/technician_notifications/scheduled_services/service_offers/settings/access_entitlements و collectionهای سطحی building_invites/managers/residents/manager_records/resident_records است.
- این Inventory ثابت است و باید با Export واقعی، Collectionهای محیطی و Rules deployed تطبیق داده شود.
- build تولیدی پنل `p-home-web` در محیط فعلی موفق است و ۶ route اصلی/static prerender می‌شوند.

### Android

- Android SDK روی `D:\Android\sdk` نصب و پیکربندی شده است.
- Android 36 و 36.1 و Build Tools 36.0.0/36.1.0 نصب شده‌اند.
- `compileDebugKotlin` پروژه Android موفق بوده است (`BUILD SUCCESSFUL`).
- Android Studio برای build الزامی نبود؛ محیط اصلی توسعه VS Code/Gradle CLI است.

- منبع قابل ویرایش در `Android APP/source` موجود است.
- ۲۶۲ فایل source/main/java شناسایی شده‌اند.
- حدود ۴٫۸۵ مگابایت Kotlin در این شاخه وجود دارد.
- وابستگی‌ها و کدهای متعدد Firebase Firestore/Auth در منبع دیده می‌شوند.
- Firebase AI، Firestore و Auth در Gradle فعال/پیکربندی شده‌اند.
- Retrofit و OkHttp در Gradle کامنت‌اند؛ API client HTTP آماده و تأیید‌شده نیست.
- Room runtime/compiler و Room KTX موجود است.
- فایل export schema در `app/schemas` موجود نیست.
- ۲۰ entity با annotation `@Entity` شامل Entity جدید `sync_outbox` در کد دیده می‌شود؛ این تعداد با تعداد ۱۹ گزارش‌شده در سند با entity جدید محلی سازگار است، اما فقط با export رسمی تأیید نمی‌شود.

### Firebase

- کدهای Firestore در حوزه‌های sync، repository و security گسترده‌اند.
- حداقل ۶۲ فایل main دارای ارجاع Firebase/Firestore هستند.
- `firebase-blueprint.json` یک مدل Entity اولیه دارد اما جایگزین Inventory و export واقعی پروژه نیست.
- فایل‌های `firebase.json` و Rules در ZIP/منبع موجود هستند؛ اعتبار و تطابق Rules با پروژه واقعی تأیید نشده است.
- تعداد واقعی Collectionها، subcollectionها، رکوردها، کاربران، Storage objects و rules محیطی تعیین نشده است.

### Sync

- کلاس‌های Firestore Sync، Repository و Realtime Coordinator وجود دارند.
- صف قدیمی SharedPreferences و implementation Room Outbox هر دو در workspace دیده می‌شوند.
- خروجی رسمی تست migration/persistence، build و تست قطع/وصل شبکه موجود یا تأیید نشده است.
- سیاست‌های LWW، conflict و idempotency برای همه دامنه‌ها از کد تأیید نشده‌اند.

### پنل وب

- پوشه جداگانه `p-home-web` شامل صفحات:
  - Dashboard
  - Tenants
  - Buildings
  - Identity
  - Subscriptions
  - Audit
- build قبلی Next.js موفق گزارش شده است.
- داده‌ها static/sample هستند و به API/Backend واقعی متصل نیستند.
- احراز هویت، authorization، CRUD و audit سروری پیاده‌سازی نشده‌اند.

### Backend و PostgreSQL

- پروژه ASP.NET Core واقعی یا PostgreSQL اجرایی در workspace یافت نشده است.
- tenant context، RLS، migrations، API routes و قراردادهای sync پیاده‌سازی نشده‌اند.

## خروجی‌های موردنیاز برای تکمیل M0

موارد زیر نیازمند صاحب دسترسی/تصمیم است:

1. دسترسی read-only به Firebase Project و فهرست Collections/Subcollections.
2. Export واقعی Firestore و Storage، در صورت استفاده.
3. نسخه Rules واقعی در پروژه و کاربر آزمایشی مجاز.
4. نمونه دیتابیس Room بی‌نام‌سازی‌شده و export رسمی schema.
5. شمارش رکوردها، روابط و اختلاف‌های شناخته‌شده.
6. تصمیم Tenant، نقش‌ها و scopeهای سازمانی.
7. واحد پول مرجع و قواعد مالی.
8. بازه جغرافیایی میزبانی و محل نگهداری Backup.
9. مالک پذیرش اختلاف داده و تأیید مالی.
10. مالک محصول برای تصمیم‌های معماری نهایی.

## ریسک‌ها

- ناتمام‌بودن Inventory می‌تواند مهاجرت ناقص و از دست رفتن داده را ایجاد کند.
- عدم نمونه Room schema/export، migration و سازگاری کلاینت را غیرقابل‌اثبات می‌کند.
- عدم دسترسی Firebase، منطق و قواعد واقعی را قابل ممیزی کامل نمی‌کند.
- اختلاف واحد پول یا قواعد ledger می‌تواند اختلاف مالی ایجاد کند.
- بدون تست Cross-Tenant نمی‌توان جداسازی داده را تضمین کرد.

## تصمیمات لازم پیش از M1

- Repo strategy: monorepo یا مخزن‌های جداگانه.
- Database tenancy نهایی.
- Backend: ASP.NET Core 10 Modular Monolith یا گزینه جایگزین مصوب.
- Token bridge/هویت موقت در دوره گذار.
- مالکیت نوشتن در دوره گذار و سیاست Cutover.
- هدف‌های RPO/RTO نهایی و محل میزبانی.

## Gate خروج M0

وضعیت اعلام‌شده توسط کاربر: هیچ Firebase Export، Storage Export/list، Rules deployed، Room schema export یا نمونه Room DB بی‌نام‌سازی‌شده‌ای در اختیار نیست. توجه: Room schema export نسخه ۱۴ از خود workspace موجود است، اما کاربر این را تأیید نکرده و برای Gate M0 باید همراه provenance و تغییرات schema تأیید شود.

M0 فقط در صورتی گذر می‌کند که خروجی‌های زیر وجود داشته باشند:

- Data Inventory تصویب‌شده.
- Data Mapping و ERD.
- Data Dictionary.
- نمونه/مقیاس واقعی داده.
- Reconciliation strategy.
- Threat Model اولیه.
- برنامه تست و Runbook.

تا دریافت این خروجی‌ها، شروع M1 به‌عنوان پیاده‌سازی production توصیه نمی‌شود.

## وضعیت مراحلی

| مرحله | وضعیت | علت |
|---|---|---|
| M0 Discovery | جزئی | ممیزی workspace انجام شده؛ داده/Rules واقعی و Export محیطی لازم است |
| M1 Foundation | مسدود | وابستگی به تصویب M0 |
| M2 Schema & Security | مسدود | پیش‌نیازهای M0/M1 |
| M3 Identity Bridge | مسدود | تنظیمات واقعی Firebase و Backend الزامی است |
| M4 Data Migration | مسدود | نیازمند داده، Mapping و قوانین مالی |
| M5 Sync Pilot | در حال ممیزی | کد/Outbox موجود است؛ API، تست و SDK تأیید نشده |
| M6 Web Admin | Prototype | UI جداگانه موجود؛ Backend و auth واقعی ندارد |
| M7 Cutover | مسدود | نیازمند Pilot، معیار عبور و rollback |
| M8 Retirement | مسدود | وابستگی واقعی Firebase هنوز تأیید نشده |
