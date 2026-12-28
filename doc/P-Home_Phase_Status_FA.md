# P-Home

# وضعیت مراحلی پروژه

آخرین به‌روزرسانی: ۲۸ دسامبر ۲۰۲۶

این فایل وضعیت اجرای مراحل سند را نگه می‌دارد. هر مرحله بعد از عبور از Gate، خروجی، مسئول تأیید و تاریخ به‌روزرسانی را اضافه کند.

| مرحله | وضعیت فعلی | خروجی موجود / بعدی | Gate اصلی |
|---|---|---|---|
| M0 Discovery | In Progress - Blocked for final gate | گزارش [M0 Discovery](/D:/project's/P-Home/doc/P-Home_M0_Discovery_Report_FA.md)؛ Data Inventory واقعی، Mapping، ERD و Rules محیطی باقی است | Data Inventory و Mapping تصویب‌شده |
| M1 Foundation | Completed - local foundation | ASP.NET Core 10، PostgreSQL dev، Docker Compose، health checks و tests پایه | Health checks و تست‌های پایه |
| M2 Schema & Security | In Progress - Foundation implemented | tenants/users/buildings، RLS و Tenant header/context؛ RBAC واقعی و تست خودکار API باقی است | Zero unauthorized cross-tenant access |
| M3 Identity Bridge | Blocked | Identity bridge و تست ورود | ورود پایلوت بدون ثبت‌نام مجدد |
| M4 Data Migration | Blocked | Export/ETL/Reconciliation | تطبیق تعداد، روابط و مبالغ |
| M5 Sync Pilot | In Progress - validation pending | Outbox Room جزئی؛ Push/Pull/cursor/idempotency/conflict/test باقی است | پایلوت یک Tenant بدون از دست رفتن عملیات |
| M6 Web Admin | Prototype | پنل Next.js جداگانه؛ API/auth/authorization واقعی باقی است | تست نقش‌ها و عملیات مدیریتی |
| M7 Cutover | Blocked | Freeze/Delta، monitoring، rollback | تأیید مالک محصول و عبور معیارها |
| M8 Retirement | Blocked | retirement plan و dependency evidence | تأیید آرشیو و نبود وابستگی |

## وضعیت فعلی فعالیت‌ها

### Blockerهای جدید

- راهکار جایگزین read-only Firestore REST موفق شد و snapshot واقعی در `export/firestore-rest-snapshot.json` ساخته شد.
- Snapshot فعلی ۲ root collection (`managers`, `residents`) و ۵ document دارد.
- Rules deployed named database دریافت شد و در `export/deployed-firestore.rules` ذخیره شد.
- Export رسمی GCS و bucket به دلیل billing غیرفعال مسدود است؛ billing فعال نشد.
- Firebase CLI احراز شد و پروژه `gen-lang-client-0951821590` قابل مشاهده است.
- Google Cloud SDK نصب و احراز شد.
- Storage inventory کامل و Users inventory هنوز تأیید نشده‌اند.
- Android SDK روی `D:\Android\sdk` نصب و با `compileDebugKotlin` موفق تأیید شده است؛ Android Studio الزام نبود.
- Room schema export نسخه ۱۴ در workspace موجود و ۲۰ table را فهرست می‌کند؛ این Export جایگزین Firebase Export یا نمونه داده واقعی نیست.
- تا زمانی که Storage/Users inventory و تصمیم‌های M0 تأیید شوند، Gate M0 برای مرحله نهایی باقی است.

### انجام‌شده

- پروژه Android قابل ویرایش استخراج شده است.
- Inventory ایستا از ۲۲ Entity در `firebase-blueprint.json` و ۳۹ match path در Rules منبع تهیه شد.
- build تولیدی پنل Next.js در محیط فعلی موفق بوده است.
- Android SDK روی `D:\Android\sdk` نصب شد.
- Android 36 و 36.1 و Build Tools 36.0/36.1 نصب شدند.
- `compileDebugKotlin` پروژه Android موفق بود (`BUILD SUCCESSFUL`).
- Room schema export نسخه ۱۴ موجود و ۲۰ table را فهرست می‌کند.
- Room Outbox و migration نسخه ۱۴ در کد اضافه شده‌اند.
- پنل Next.js جداگانه در پوشه `p-home-web` ایجاد شده است.
- ممیزی ایستا و گزارش M0 اولیه تهیه شده است.

### در انتظار اطلاعات/مجوز

- دسترسی read-only به Firebase.
- Export واقعی Firestore/Storage.
- Rules واقعی محیط.
- Room schema export و نمونه دیتابیس بی‌نام‌سازی‌شده.
- تصمیم‌های Tenant، مالی، میزبانی و Backup.
- مجوزهای مستقل برای اجرای هر مرحله.

### اقدامات بعدی بدون نیاز به دسترسی خارجی

- تکمیل inventory کد، Collectionها و مسیرهای sync از روی منبع موجود.
- تهیه Data Mapping پیشنهادی اولیه.
- بررسی status و خطاهای build Android، در صورت در دسترس بودن SDK.
- بررسی lint/build پنل وب.
- تهیه checklist Gate و ADRهای تصمیم‌نیاز.

## قانون به‌روزرسانی

1. پس از پایان هر مرحله، وضعیت از `In Progress`/`Blocked` به `Completed` تغییر کند.
2. در کنار هر مرحله، خروجی، شواهد validation و تأییدکننده ثبت شود.
3. مراحل اجرای production فقط با مجوز مستقل شروع شوند.
4. در صورت Blocker، علت و داده یا مجوز لازم در همین فایل ثبت شود.
