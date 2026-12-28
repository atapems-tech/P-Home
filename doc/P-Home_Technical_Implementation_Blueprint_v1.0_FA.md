P-HOME CLOUD

# سند اجرایی پیاده‌سازی فنی

معماری، پایگاه داده، امنیت و مهاجرت

نسخه ۱.۰ \| ۲۸ دسامبر ۲۰۲۶

مبنای تصمیم: PostgreSQL مرکزی + پنل مدیریت وب + مهاجرت تدریجی از
Firebase

وضعیت سند: پیشنهادی برای تصویب فنی؛ هنوز مجوز اجرای تغییرات محسوب
نمی‌شود.

مبنای بررسی: فایل ZIP بارگذاری‌شده از پروژه Android Studio / Google AI
Studio. این سند تفکیک می‌کند میان واقعیت‌های مشاهده‌شده در سورس، تصمیم‌های
معماری پیشنهادی و مواردی که باید در فاز صفر با داده و اجرای واقعی تأیید
شوند.

# کنترل سند

# خلاصه مدیریتی

هدف، تبدیل اپلیکیشن اندرویدی فعلی به یک پلتفرم SaaS چندمستاجری است؛
به‌گونه‌ای که چند مشتری مستقل بتوانند ساختمان‌ها، واحدها، ساکنان، امور
مالی، تعمیرات، خدمات، اسناد و کاربران خود را مدیریت کنند. اپلیکیشن
Android با Room به‌عنوان پایگاه داده محلی و قابلیت Offline حفظ می‌شود، اما
PostgreSQL مرجع نهایی داده (System of Record) خواهد شد.

مهاجرت به‌صورت مرحله‌ای انجام می‌شود. Firebase در ابتدای پروژه حذف نمی‌شود؛
ابتدا ساختار داده، قوانین دسترسی و رفتار همگام‌سازی مستند و آزمایش می‌شود،
سپس Backend و PostgreSQL ساخته می‌شوند، داده‌ها به‌صورت کنترل‌شده منتقل
می‌شوند و پس از اثبات صحت و امکان بازگشت، ترافیک به مسیر جدید منتقل خواهد
شد.

تصمیم مهم معماری: انتخاب ASP.NET Core برای Backend در این سند یک پیشنهاد
است، نه واقعیت موجود در ZIP. در فایل فعلی Backend اختصاصی ASP.NET Core
یا PostgreSQL مشاهده نشده است.

# ۱. اهداف، دامنه و خارج از دامنه

## ۱.۱ اهداف

-   ایجاد لایه مرکزی SaaS برای مدیریت مشتریان، اشتراک‌ها و ساختمان‌ها.

-   جداسازی قطعی داده‌ها و دسترسی‌ها در سطح Tenant و Building.

-   حفظ اپلیکیشن Android و قابلیت کار آفلاین آن.

-   انتقال تدریجی مرجع داده از Firestore به PostgreSQL.

-   ایجاد پنل وب مستقل برای Platform Super Admin و مدیران مشتری.

-   ایجاد Backup، بازیابی نقطه‌ای، ثبت رخداد و مانیتورینگ.

-   حفظ تاریخچه مالی و جلوگیری از ثبت تکراری عملیات در همگام‌سازی.

## ۱.۲ خارج از دامنه فاز نخست

-   بازنویسی کامل UI یا منطق کسب‌وکار اپلیکیشن Android.

-   حذف فوری Firebase Auth یا Firestore.

-   Microservices، Kubernetes و زیرساخت پیچیده چندمنطقه‌ای در شروع.

-   انتقال بدون نگاشت و اعتبارسنجی داده‌ها.

-   فعال‌سازی دسترسی مدیر مرکزی به محتوای شخصی مشتری بدون فرایند مجوز و
    Audit.

# ۲. یافته‌های سورس و محدودیت ممیزی

محدودیت: این بررسی، ممیزی ایستا بر اساس ZIP است. اجرای Build، تست‌های
Android، استخراج کامل داده زنده Firebase، شمارش واقعی اسناد Firestore،
ارزیابی قواعد Firebase در محیط واقعی، تست بار و ممیزی امنیتی اجرایی در
این مرحله انجام نشده است. بنابراین تعداد واقعی رکوردهای ابری، کیفیت
داده، کامل‌بودن Sync و وضعیت استقرار فعلی هنوز تأیید نشده‌اند.

# ۳. معماری هدف

## ۳.۱ الگوی معماری

Modular Monolith انتخاب اولیه است. ماژول‌ها در یک Backend قابل استقرار
قرار می‌گیرند، اما مرزهای دامنه، قراردادها و مالکیت داده مشخص می‌مانند.
استخراج سرویس مستقل فقط زمانی انجام می‌شود که مقیاس، تیم یا نیاز عملیاتی
آن را توجیه کند.

## ۳.۲ مرزبندی دامنه

-   Platform: مدیریت کل سرویس، سیاست‌ها و عملیات مرکزی.

-   Tenant: مشتری یا شرکت مدیریت ساختمان و تنظیمات اشتراک.

-   Building: ساختمان‌های تحت مدیریت یک Tenant.

-   Building Operations: واحد، مالکیت/سکونت، ساکن، مدیر و تردد.

-   Finance: دوره مالی، قواعد شارژ، بدهی، پرداخت، هزینه و دفتر ثبت مالی.

-   Maintenance: درخواست تعمیر، سفارش کار، سرویسکار و خدمات زمان‌بندی‌شده.

-   Communication: اطلاعیه، اعلان و گفتگو در صورت تأیید دامنه.

-   Documents: فراداده اسناد و ذخیره‌سازی فایل خارج از دیتابیس.

-   Identity & Access: هویت، عضویت، نقش و محدوده دسترسی.

-   Sync: عملیات ورودی/خروجی، هم‌زمانی و تعارض.

# ۴. مدل چندمستاجری و کنترل دسترسی

مدل پایه پیشنهادی: یک PostgreSQL Database و یک Schema عملیاتی مشترک، با
tenant_id روی تمام جداول متعلق به مشتری. برای شروع، Database-per-Tenant
توصیه نمی‌شود؛ مگر آنکه الزام قراردادی، مقرراتی یا مشتری Enterprise
نیازمند جداسازی فیزیکی باشد.

## ۴.۱ سلسله‌مراتب

Platform → Tenant → Building → Unit / Residents / Finance / Maintenance
/ Documents

## ۴.۲ نقش‌های پایه

## ۴.۳ قواعد اجباری جداسازی

-   Tenant از Claim هویت احراز‌شده و عضویت معتبر سرور تعیین شود؛
    tenant_id ارسالی کلاینت به‌تنهایی معتبر نیست.

-   تمام جداول Tenant-owned دارای tenant_id غیرقابل‌تهی و ایندکس مناسب
    باشند.

-   Foreign Keyهای مرکب (tenant_id, parent_id) از اتصال رکوردهای
    Tenantهای مختلف جلوگیری کنند.

-   PostgreSQL Row Level Security برای جداول حساس فعال و FORCE ROW LEVEL
    SECURITY اعمال شود.

-   اتصال Backend با نقش دیتابیس محدود، فاقد SUPERUSER و BYPASSRLS انجام
    شود.

-   Tenant Context با SET LOCAL درون تراکنش تنظیم شود تا از نشت Context
    در Connection Pool جلوگیری شود.

-   دسترسی اضطراری Platform باید مسیر جداگانه، زمان‌دار، دارای دلیل، ثبت
    رخداد و در صورت امکان تأیید دو نفره داشته باشد.

-   تست منفی Cross-Tenant برای هر Endpoint و هر ماژول داده‌ای اجباری
    باشد.

# ۵. مدل منطقی پایگاه داده

این بخش مدل مفهومی نسخه اول است، نه DDL نهایی. نام‌ها پیشنهادی‌اند و باید
با Entityها، Firestore Collections، مستندات مالی و قواعد واقعی اپلیکیشن
تطبیق داده شوند.

## ۵.۱ قواعد داده

-   شناسه داخلی مرکزی UUID باشد؛ شناسه‌های فعلی Firebase و Room در
    ستون‌های legacy/external نگهداری شوند تا نگاشت و تطبیق ممکن باشد.

-   زمان‌ها در Backend و PostgreSQL با TIMESTAMPTZ و UTC ذخیره شوند؛
    نمایش تاریخ شمسی در لایه UI انجام شود.

-   مبالغ مالی با BIGINT یا NUMERIC و واحد پول صریح ذخیره شوند؛ واحد
    ریال/تومان و تبدیل‌ها باید در قرارداد API شفاف باشند.

-   برای پرداخت‌ها و ثبت‌های دفتر کل، Update/Delete فیزیکی ممنوع یا بسیار
    محدود باشد؛ اصلاح از طریق reversal/adjustment انجام شود.

-   اطلاعات مالکیت و سکونت دارای بازه اعتبار (valid_from, valid_to)
    باشند.

-   حذف منطقی برای موجودیت‌های عملیاتی فقط با سیاست نگهداری و Audit؛ برای
    اسناد حساس و داده شخصی، سیاست حذف قانونی تعریف شود.

-   برای فایل‌ها، hash، اندازه، MIME type، مالکیت Tenant و سطح دسترسی ثبت
    شود.

# ۶. قرارداد همگام‌سازی Android

## ۶.۱ تغییر لازم در صف محلی

در سورس فعلی OfflineSyncQueueStore از SharedPreferences و JSON استفاده
می‌کند، صف حداکثر 250 عملیات دارد و برای هر مسیر سند از Last-Write-Wins
استفاده می‌کند. این صف برای مهاجرت به Sync API باید با Outbox مبتنی بر
Room جایگزین شود. در دوره گذار، صف موجود حذف یا پاک‌سازی نشود تا عملیات
در انتظار تعیین تکلیف شوند.

## ۶.۲ رفتار Push/Pull

-   Push: دستگاه Batch عملیات را با شناسه‌های یکتا ارسال می‌کند؛ سرور
    احراز هویت، Tenant، مجوز، نسخه و Idempotency را بررسی می‌کند.

-   سرور هر عملیات را در تراکنش اعمال می‌کند و نتیجه مستقل هر
    operation_id را برمی‌گرداند.

-   Pull: دستگاه با cursor یا change token تغییرات مجاز را دریافت می‌کند؛
    cursor به‌ازای Tenant/کاربر/دستگاه کنترل می‌شود.

-   حذف‌ها با Tombstone یا رویداد حذف قابل همگام‌سازی هستند؛ حذف فیزیکی
    فوری باعث ناسازگاری دستگاه‌های آفلاین می‌شود.

-   Retry با exponential backoff و jitter انجام می‌شود؛ خطای دائمی به
    Dead Letter/Needs Review منتقل می‌شود.

-   تغییرات مالی از فرمان‌های دامنه و Idempotency استفاده می‌کنند؛ نه
    ادغام ساده JSON.

## ۶.۳ سیاست تعارض

# ۷. طراحی API

قرارداد API باید با OpenAPI نسخه‌بندی شود. خطاها دارای code پایدار،
correlation_id و پیام قابل نمایش باشند. API نباید Entity دیتابیس را
مستقیم به کلاینت serialize کند؛ DTOهای نسخه‌بندی‌شده و قراردادهای دامنه
لازم‌اند.

# ۸. پنل مدیریت وب

پنل Tenant Admin و Building Admin در فاز بعدی یا به‌صورت بخش‌های مجزا با
همان Frontend ساخته می‌شود؛ اما Policy و API آن‌ها از Platform Admin جدا
خواهد بود. پنهان‌کردن منو در UI جایگزین کنترل مجوز در Backend نیست.

# ۹. امنیت و حاکمیت داده

-   اعتبارسنجی توکن در Backend؛ بررسی امضا، issuer، audience، expiration
    و وضعیت کاربر.

-   نگاشت Firebase UID به users/external_identities در PostgreSQL؛ UID
    هرگز به‌تنهایی مجوز دسترسی محسوب نشود.

-   MFA برای Platform Admin و حساب‌های ممتاز.

-   RBAC همراه با Scope (Tenant/Building/Unit/Assignment).

-   RLS و Foreign Key مرکب برای جداسازی Tenant.

-   مدیریت Secrets خارج از مخزن و خارج از فایل ZIP؛ چرخش و حداقل دسترسی.

-   TLS اجباری، محدودیت نرخ، اعتبارسنجی ورودی، CORS محدود و محافظت در
    برابر حملات رایج.

-   Audit برای تغییر نقش، تعلیق Tenant، مشاهده داده حساس، خروجی‌گرفتن و
    Restore.

-   رمزنگاری Backup و فایل‌های حساس؛ کلیدها جدا از Backup نگهداری شوند.

-   سیاست نگهداری و حذف داده شخصی، رضایت/مبنای پردازش، دسترسی موضوع داده
    و پاسخ به رخداد.

-   برای عرضه در اتحادیه اروپا، بررسی GDPR، قرارداد پردازش داده، محل
    میزبانی، انتقال برون‌مرزی و نقش Controller/Processor با مشاور حقوقی.

# ۱۰. Backup و Disaster Recovery

RPO/RTO فوق اهداف طراحی هستند، نه تضمین. تحقق آن‌ها به معماری ذخیره‌سازی،
ظرفیت شبکه، اندازه دیتابیس، اتوماسیون و تمرین بازیابی وابسته است.

# ۱۱. راهبرد مهاجرت Firebase به PostgreSQL

## ۱۱.۱ قاعده جلوگیری از Dual-Write ناسازگار

در هر دامنه داده، یک مرجع نوشتن مشخص باشد. در دوره مهاجرت از نوشتن
هم‌زمان و مستقل در Firestore و PostgreSQL اجتناب شود، مگر با الگوی
Outbox/CDC کنترل‌شده و قابلیت Reconciliation. ترجیح عملی: مهاجرت
دامنه‌به‌دامنه؛ ابتدا یک دامنه کم‌ریسک، سپس دامنه‌های عملیاتی و در آخر مالی.

## ۱۱.۲ ترتیب پیشنهادی دامنه‌ها

1.  تنظیمات و داده‌های مرجع کم‌ریسک.

2.  ساختمان، واحد و عضویت‌ها پس از تثبیت Tenant.

3.  اعلان‌ها و اسناد با کنترل دسترسی.

4.  درخواست تعمیر و گردش سفارش.

5.  دوره مالی، شارژ، پرداخت و هزینه فقط پس از تطبیق کامل حساب‌ها.

# ۱۲. برنامه آزمون و معیار پذیرش

# ۱۳. ریسک‌ها و کنترل‌ها

# ۱۴. ساختار پیشنهادی مخازن و پروژه‌ها

برای کاهش coupling، مخازن را می‌توان جدا نگه داشت؛ اما نسخه‌بندی API و
قراردادهای مشترک باید هماهنگ باشند.

-   p-home-android: اپلیکیشن Android و Room/Sync Client.

-   p-home-api: ASP.NET Core API، ماژول‌ها و قراردادهای OpenAPI.

-   p-home-admin: پنل وب مدیریت مرکزی.

-   p-home-infrastructure: اسکریپت‌های استقرار، مانیتورینگ و Backup؛ بدون
    قرار دادن Secrets.

-   p-home-data-migration: ابزارهای Export/Transform/Load، گزارش تطبیق و
    Runbook.

اگر فعلاً یک مخزن واحد انتخاب شود، ساختار پوشه‌ای و مرزهای build باید
مستقل باقی بمانند. انتخاب نهایی Repo Strategy در M1 ثبت می‌شود.

# ۱۵. برنامه تحویل و مسئولیت‌ها

برآورد زمان و نفر-روز عمداً در این نسخه درج نشده است؛ تا زمانی که حجم
واقعی داده Firebase، تعداد جریان‌های Sync، تعداد صفحه‌های پنل و ظرفیت تیم
مشخص نشود، زمان‌بندی عددی قابل اتکا نیست.

# ۱۶. پیش‌نیازهای شروع فاز صفر

-   دسترسی Read-only به Firebase Project و فهرست Collectionها/Rules؛
    بدون افشای کلید خصوصی یا Secret.

-   نسخه پشتیبان Export از Firestore و اطلاعات مربوط به Storage، در صورت
    استفاده.

-   فایل‌های Room schema export و نمونه دیتابیس محلی بی‌نام‌سازی‌شده، در
    صورت وجود داده واقعی.

-   تأیید نقش‌های کسب‌وکار و اینکه Tenant دقیقاً نماینده چه نوع مشتری است.

-   تعیین واحد پول مرجع و قواعد مالی/گردش تأیید پرداخت.

-   تعیین محل میزبانی سرور، محل نگهداری Backup و بازار جغرافیایی هدف.

-   تعیین مالک تصمیم برای پذیرش اختلاف داده و تأیید مالی.

# ۱۷. مجوزها و محدودیت اجرا

این سند مجوز اجرای تغییرات نیست. تا دریافت تأیید صریح جداگانه، اقدامات
زیر ممنوع‌اند:

-   تغییر یا حذف کد Android، Firebase Rules یا تنظیمات Google Cloud.

-   ایجاد/تغییر دیتابیس یا اجرای Migration روی محیط واقعی.

-   نصب نرم‌افزار روی سرور یا تغییر Firewall/DNS/SSL.

-   تغییر حساب‌های کاربری، نقش‌ها، Secretها یا دسترسی‌ها.

-   انتقال، حذف یا بازنویسی داده واقعی.

خروجی فاز صفر باید صرفاً گزارش، ERD، Data Mapping، Threat Model، برنامه
تست و Runbook باشد. پس از بررسی این خروجی‌ها، برای هر فاز مجوز اجرایی
مستقل اخذ شود.

# ۱۸. تصمیم‌های معماری نیازمند تصویب نهایی

# پیوست A --- واژه‌نامه

| موضوع \| مقدار \|

| --- \| --- \|

| محصول \| P-Home / P-Home Cloud \|

| نوع محصول \| پلتفرم SaaS چندمستاجری مدیریت ساختمان \|

| کلاینت موجود \| Android --- Kotlin / Jetpack Compose / Room \|

| Backend هدف \| ASP.NET Core Web API (پیشنهاد) \|

| پایگاه داده مرکزی \| PostgreSQL \|

| پنل مدیریت \| وب مستقل؛ پیشنهاد Next.js + TypeScript \|

| روش مهاجرت \| تدریجی؛ حفظ Firebase در دوره گذار \|

| محدوده این سند \| طراحی و برنامه اجرا؛ بدون اعمال تغییر در سورس،
  دیتابیس یا سرور \|

| مورد \| یافته قابل مشاهده در ZIP \| اثر معماری \|

| --- \| --- \| --- \|

| Android \| Kotlin و Jetpack Compose در Gradle و ساختار سورس \| کلاینت
  فعلی حفظ می‌شود. \|

| Room \| AppDatabase با version=13 و exportSchema=true؛ ۱۹ Entity
  ثبت‌شده \| Room به‌عنوان دیتابیس محلی حفظ می‌شود. \|

| Cloud \| وابستگی‌های Firebase Firestore و Firebase Auth در Gradle
  فعال‌اند \| Firebase در دوره گذار باقی می‌ماند. \|

| Sync \| کلاس‌های Firestore Sync، Repository و Realtime Coordinator
  موجودند \| باید قراردادهای فعلی Sync استخراج و جایگزین تدریجی شوند. \|

| Offline Queue \| OfflineSyncQueueStore از SharedPreferences/JSON
  استفاده می‌کند؛ MAX_QUEUE_SIZE=250 و MAX_RETRY_ATTEMPTS=8 \| برای
  عملیات حساس، صف Room با وضعیت پایدار و بدون حذف خاموش لازم است. \|

| Queue semantics \| کد صف برای یک سند از الگوی Last-Write-Wins استفاده
  می‌کند \| این سیاست برای پرداخت/مالی و رویدادهای غیرقابل‌تکرار قابل
  تعمیم نیست. \|

| HTTP client \| Retrofit و OkHttp در Gradle به‌صورت کامنت دیده می‌شوند \|
  API Client هنوز باید طراحی و اضافه شود. \|

| Web Admin \| در ساختار ZIP پنل وب مستقل مشاهده نشد \| پنل وب پروژه
  جدید مستقلی خواهد بود. \|

| PostgreSQL \| در ZIP نشانه‌ای از اتصال PostgreSQL وجود ندارد \|
  Database و Backend از ابتدا ایجاد می‌شوند. \|

| لایه \| فناوری / الگو \| مسئولیت \|

| --- \| --- \| --- \|

| Android \| Kotlin + Jetpack Compose \| رابط کاربری و عملیات موبایل \|

| Local Persistence \| Room / SQLite \| کش محلی، عملیات آفلاین و Outbox
  \|

| Web Admin \| Next.js + TypeScript \| پنل Platform، Tenant و Building
  \|

| Backend \| ASP.NET Core Web API \| قواعد کسب‌وکار، احراز هویت، مجوزدهی
  و Sync \|

| Database \| PostgreSQL + Npgsql + EF Core \| مرجع اصلی داده \|

| Cache / Jobs \| Redis و Hangfire یا Quartz \| کش و پردازش‌های پس‌زمینه؛
  پس از نیازسنجی \|

| Object Storage \| S3-compatible / MinIO \| تصاویر، مدارک و پیوست‌ها \|

| Observability \| Structured Logs + Metrics + Alerts \| پایش سلامت و
  رخدادها \|

| Backup \| Base Backup + WAL Archive + Offsite \| بازیابی و تداوم
  کسب‌وکار \|

| نقش \| محدوده \|

| --- \| --- \|

| Platform Super Admin \| مدیریت سرویس و Tenantها؛ دسترسی عملیاتی حساس
  با دلیل، مجوز و Audit. \|

| Platform Support \| پشتیبانی محدود و زمان‌دار؛ بدون دسترسی پیش‌فرض به
  داده حساس. \|

| Tenant Owner/Admin \| مدیریت سازمان و ساختمان‌های مجاز Tenant. \|

| Building Manager \| مدیریت یک یا چند ساختمان مشخص. \|

| Resident / Owner \| دسترسی به اطلاعات و عملیات مجاز واحد/عضویت خود. \|

| Technician / Provider \| فقط سفارش‌ها و اطلاعات لازم برای مأموریت
  تخصیص‌یافته. \|

| دامنه \| جداول پیشنهادی \| ملاحظات \|

| --- \| --- \| --- \|

| Platform \| platform_users, tenants, tenant_settings \| مدیریت مشتری و
  تنظیمات سطح پلتفرم \|

| Subscription \| plans, plan_features, subscriptions,
  subscription_events, usage_counters \| اشتراک و محدودیت‌های قابل
  پیکربندی \|

| Identity \| users, external_identities, tenant_memberships, roles,
  permissions, role_permissions, user_roles \| نگاشت Firebase UID و
  نقش‌های محدود به Scope \|

| Building \| buildings, building_memberships, building_configs \| هر
  ساختمان متعلق به یک Tenant \|

| Units \| units, unit_ownerships, unit_occupancies, residents \| مالکیت
  از سکونت تفکیک شود؛ تاریخچه حفظ شود \|

| Finance \| charge_rules, financial_periods, charges, payments,
  payment_allocations, expenses, ledger_entries, refunds, adjustments \|
  ثبت مالی append-only و قابل ردگیری \|

| Maintenance \| maintenance_tickets, repair_orders,
  work_order_status_history, technicians, technician_assignments,
  service_offers, scheduled_services \| گردش وضعیت و سوابق حفظ شود \|

| Community \| announcements, visitor_logs, notifications,
  conversations/messages (در صورت وجود) \| دسترسی هر رکورد محدود به
  ساختمان/کاربر \|

| Documents \| documents, document_versions, document_access_grants \|
  فایل در Object Storage؛ متادیتا در PostgreSQL \|

| Audit \| audit_events, security_events, admin_access_sessions \| ثبت
  actor، action، target، زمان، correlation و reason \|

| Sync \| sync_operations, sync_cursors, client_devices,
  idempotency_records, outbox_messages \| قابلیت Retry، ترتیب و
  Idempotency \|

| فیلد Outbox \| شرح \|

| --- \| --- \|

| operation_id \| UUID یکتای عملیات در دستگاه \|

| tenant_id / building_id \| Scope عملیاتی؛ سرور آن را اعتبارسنجی می‌کند
  \|

| entity_type / entity_id \| نوع و شناسه رکورد \|

| operation_type \| Create / Update / Delete یا فرمان دامنه \|

| payload \| محتوای تغییر با نسخه قرارداد \|

| base_version \| نسخه‌ای که تغییر بر مبنای آن ساخته شده \|

| client_mutation_id \| کلید Idempotency \|

| created_at_client \| زمان ایجاد در دستگاه؛ صرفاً داده کمکی \|

| status \| Pending / InFlight / Synced / Conflict / Failed \|

| attempt_count / next_retry_at \| مدیریت Retry و Backoff \|

| last_error_code \| کد خطای قابل پشتیبانی، بدون داده حساس \|

| نوع داده \| سیاست \|

| --- \| --- \|

| ترجیحات محلی UI \| آخرین تغییر محلی؛ خارج از داده مشترک \|

| اطلاعات ساختمان/واحد \| Optimistic Concurrency با version/row_version
  \|

| پروفایل ساکن \| کنترل نسخه و نمایش تعارض برای فیلدهای حساس \|

| پرداخت و تراکنش \| فرمان غیرقابل‌تکرار با Idempotency و ثبت مالی اتمیک
  \|

| تردد و رویداد \| Append-only با شناسه یکتا \|

| وضعیت سفارش تعمیر \| State Machine سرور و تاریخچه انتقال وضعیت \|

| موقعیت زنده سرویسکار \| داده پرتکرار با سیاست نگهداری کوتاه و مجوز
  دقیق \|

| مسیر پایه \| مسئولیت \|

| --- \| --- \|

| /api/v1/auth/\* \| ورود، تمدید نشست و اتصال هویت خارجی \|

| /api/v1/me \| پروفایل و عضویت‌های کاربر \|

| /api/v1/tenants/\* \| مدیریت Tenant توسط نقش مجاز \|

| /api/v1/buildings/\* \| ساختمان و تنظیمات \|

| /api/v1/buildings/{id}/units/\* \| واحدها و اشغال/مالکیت \|

| /api/v1/finance/\* \| دوره مالی، شارژ، پرداخت و گزارش \|

| /api/v1/maintenance/\* \| درخواست، سفارش و سرویسکار \|

| /api/v1/documents/\* \| متادیتا و دسترسی فایل \|

| /api/v1/sync/push \| ارسال Batch تغییرات \|

| /api/v1/sync/pull \| دریافت تغییرات با cursor \|

| /api/v1/admin/\* \| عملیات Platform Admin با Policy اختصاصی \|

| /health/live, /health/ready \| سلامت فرآیند و وابستگی‌ها \|

| بخش \| قابلیت‌های نسخه اول \|

| --- \| --- \|

| Platform Dashboard \| تعداد Tenant، ساختمان، کاربران، وضعیت سرویس و
  هشدارهای مهم \|

| Tenant Management \| ایجاد، تعلیق، فعال‌سازی، مشاهده پلن و مصرف منابع
  \|

| Building Registry \| فهرست ساختمان‌ها و ارتباط آن‌ها با Tenant \|

| Identity & Access \| مدیریت کاربران، عضویت‌ها، نقش‌ها و نشست‌ها \|

| Plans & Subscriptions \| پلن، ویژگی‌ها، سقف ساختمان/واحد و تاریخ تمدید
  \|

| Audit & Security \| رخدادها، ورودهای حساس و دسترسی پشتیبانی \|

| Backup Center \| آخرین Backup، نتیجه Restore Test و هشدار شکست \|

| Operations \| سلامت API، DB، صف‌ها، فضای ذخیره‌سازی و خطاها \|

| Support \| تیکت‌ها و دسترسی موقت پشتیبانی با دلیل \|

| کنترل \| هدف اولیه پیشنهادی \| شرط پذیرش \|

| --- \| --- \| --- \|

| Base Backup \| روزانه \| Backup کامل و قابل بازیابی روی محیط جدا \|

| WAL Archiving \| پیوسته \| آرشیو امن و قابل بازیابی تا نقطه زمانی هدف
  \|

| Offsite Copy \| روزانه یا پیوسته متناسب با RPO \| حساب/دسترسی مستقل و
  رمزنگاری‌شده \|

| Retention \| روزانه ۳۰ روز، هفتگی ۱۲ هفته، ماهانه ۱۲ ماه \| سیاست
  نهایی بر اساس هزینه و مقررات \|

| Restore Drill \| ماهانه \| بازیابی در محیط ایزوله و ثبت زمان/نتیجه \|

| DR Exercise \| فصلی \| اجرای سناریوی از دسترس خارج‌شدن سرور اصلی \|

| RPO \| هدف اولیه ۱۵ دقیقه \| با WAL و تست عملی اثبات شود \|

| RTO \| هدف اولیه ۴ ساعت \| با Runbook و محیط بازیابی اثبات شود \|

| مرحله \| فعالیت \| خروجی/دروازه عبور \|

| --- \| --- \| --- \|

| M0 --- Discovery \| فهرست Collection/Subcollection، Rules، مدل‌ها،
  کاربران، فایل‌ها و داده‌های محلی؛ شمارش و نمونه‌برداری \| Data Inventory
  و Data Mapping تصویب‌شده \|

| M1 --- Foundation \| ایجاد Repo/CI، Backend، PostgreSQL، محیط
  Dev/Test، Secrets و Logging \| Health checks و تست‌های پایه \|

| M2 --- Schema & Security \| جداول، Constraints، RLS، نقش‌ها، Tenant
  Context و تست Cross-Tenant \| تست جداسازی صددرصد موفق \|

| M3 --- Identity Bridge \| اتصال Firebase UID به هویت مرکزی و
  اعتبارسنجی توکن \| ورود بدون ثبت‌نام مجدد در پایلوت \|

| M4 --- Data Migration \| Export، تبدیل، بارگذاری، نگهداری Legacy IDs و
  Reconciliation \| تطبیق تعداد، روابط و مبالغ مالی \|

| M5 --- Sync Pilot \| Outbox Room، Push/Pull، Cursor، Idempotency و
  Conflict Handling \| پایلوت یک Tenant بدون از دست‌رفتن عملیات \|

| M6 --- Web Admin \| Platform Admin و Tenant/Building Admin اولیه \|
  تست نقش‌ها و عملیات مدیریتی \|

| M7 --- Cutover \| Freeze/Delta Sync، تغییر مسیر نوشتن، مانیتورینگ و
  Rollback Window \| تأیید مالک محصول و عبور از معیارها \|

| M8 --- Firebase Retirement \| غیرفعال‌سازی تدریجی نوشتن و سپس سرویس‌های
  غیرضروری \| تأیید آرشیو و نبود وابستگی باقیمانده \|

| حوزه \| آزمون \| معیار قبولی \|

| --- \| --- \| --- \|

| Tenant Isolation \| کاربر Tenant A با شناسه/URL/Body دستکاری‌شده به
  Tenant B دسترسی ندارد \| صفر دسترسی غیرمجاز در تست خودکار \|

| Authorization \| آزمون نقش و Scope در تمام Endpointهای حساس \| تمام
  مسیرها Policy دارند \|

| Migration \| مقایسه شمارش، شناسه، ارتباط و نمونه داده \| هیچ اختلاف
  توضیح‌نداده‌شده \|

| Finance \| تطبیق مجموع بدهکار/بستانکار، پرداخت و مانده \| تطبیق کامل
  با قواعد مصوب \|

| Idempotency \| ارسال چندباره یک عملیات پرداخت \| فقط یک اثر مالی \|

| Offline \| قطع اینترنت، ثبت عملیات، بستن برنامه و اتصال مجدد \| عملیات
  Pending از بین نمی‌رود \|

| Conflict \| ویرایش هم‌زمان از دو دستگاه \| تعارض طبق سیاست دامنه حل یا
  گزارش می‌شود \|

| Backup \| بازیابی Backup و WAL در محیط جدا \| Restore موفق و زمان
  ثبت‌شده \|

| Security \| SAST/Dependency/DAST و بررسی Secrets \| هیچ یافته
  بحرانی/بالای حل‌نشده پیش از انتشار \|

| Performance \| بارگذاری سناریوهای هم‌زمانی واقعی \| اهداف
  Latency/Throughput پس از Baseline تصویب شوند \|

| ریسک \| شدت \| کنترل \|

| --- \| --- \| --- \|

| از دست‌رفتن عملیات صف آفلاین در مهاجرت \| بحرانی \| تخلیه و تطبیق صف
  قبل از تغییر مسیر؛ Outbox جدید؛ ممنوعیت پاک‌سازی خودکار \|

| نشت داده بین Tenantها \| بحرانی \| RLS، FK مرکب، Tenant Context و تست
  منفی \|

| اختلاف مالی پس از تبدیل \| بحرانی \| نگاشت واحد پول، تطبیق دفترکل و
  تأیید مالی \|

| دو مرجع نوشتن هم‌زمان \| بالا \| مالکیت نوشتن دامنه‌ای و Cutover
  کنترل‌شده \|

| ناقص‌بودن داده Firestore \| بالا \| Inventory، Export کامل، شمارش و
  Reconciliation \|

| وابستگی پنهان به Firebase \| بالا \| جست‌وجوی کد، تست سناریو و مرحله
  Retirement \|

| عدم امکان بازیابی Backup \| بحرانی \| Restore Drill و Offsite مستقل \|

| دسترسی بیش‌ازحد پشتیبانی \| بالا \| Just-in-Time access، reason،
  approval و Audit \|

| بسته کاری \| خروجی \| وابستگی/مسئول تأیید \|

| --- \| --- \| --- \|

| Architecture & Data Discovery \| Data inventory، ERD، Data Dictionary،
  ADRها \| معمار + مالک محصول \|

| Backend Foundation \| API، DB، CI، Observability \| تیم Backend \|

| Security Foundation \| Tenant/RLS/RBAC/Auth \| Backend + امنیت \|

| Migration Tooling \| Export/ETL/Reconciliation \| Data Engineer + مالک
  داده \|

| Android Sync \| Outbox، Push/Pull و تست آفلاین \| Android + Backend \|

| Admin Web \| Super Admin و مدیریت Tenant \| Web Team + مالک محصول \|

| Backup/DR \| Runbook، Backup و Restore evidence \| DevOps/SRE \|

| Pilot & Cutover \| گزارش پایلوت، Rollback و تأیید انتشار \| مالک
  محصول + تیم عملیات \|

| تصمیم \| پیشنهاد فعلی \| وضعیت \|

| --- \| --- \| --- \|

| Backend \| ASP.NET Core 10 Modular Monolith \| پیشنهاد؛ نیازمند تأیید
  \|

| Database tenancy \| Shared DB / Shared Schema + tenant_id + RLS \|
  پیشنهاد؛ نیازمند تأیید \|

| Web Admin \| Next.js + TypeScript \| پیشنهاد؛ نیازمند تأیید \|

| Auth transition \| Firebase Auth token bridge در دوره گذار \| نیازمند
  بررسی تنظیمات واقعی Firebase \|

| Sync \| Room Outbox + API Push/Pull + Idempotency \| الزام معماری \|

| Financial ledger \| Append-only ledger + reversal/adjustment \|
  نیازمند تأیید قواعد مالی \|

| Hosting region \| انتخاب بر اساس بازار، حریم خصوصی و محل داده \| باز
  \|

| RPO/RTO \| ۱۵ دقیقه / ۴ ساعت هدف اولیه \| نیازمند آزمون و تصویب \|

| اصطلاح \| معنا \|

| --- \| --- \|

| Tenant \| مشتری مستقل پلتفرم SaaS \|

| Control Plane \| لایه مدیریت کل پلتفرم و مشتریان \|

| Data Plane \| لایه پردازش عملیات ساختمان‌ها \|

| RLS \| Row Level Security در PostgreSQL \|

| Outbox \| صف پایدار عملیات محلی/سروری برای تحویل قابل‌اعتماد \|

| Idempotency \| تضمین اینکه تکرار درخواست اثر تجاری تکراری ایجاد نکند
  \|

| RPO \| حداکثر نقطه زمانی قابل‌قبول برای از دست‌رفتن داده \|

| RTO \| حداکثر زمان هدف برای بازگشت سرویس \|

| Cutover \| انتقال کنترل‌شده مسیر اصلی ترافیک/نوشتن به سامانه جدید \|

| Reconciliation \| تطبیق شمارش، روابط و مقادیر داده مبدأ و مقصد \|
