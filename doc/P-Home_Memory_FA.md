# P-Home

# فایل حافظه پروژه

آخرین به‌روزرسانی: ۲۸ دسامبر ۲۰۲۶

این فایل حافظه‌ی کاری پروژه P-Home است. اطلاعاتی که کاربر یا فرآیند پروژه تأیید می‌کند در اینجا ثبت می‌شود. Secretها، کلید خصوصی، credentialها و داده‌های محرمانه در این فایل قرار نمی‌گیرند.

## هدف پروژه

- تبدیل برنامه Android فعلی به پلتفرم SaaS چندمستاجری مدیریت ساختمان.
- حفظ اپلیکیشن Android و قابلیت offline آن در دوره گذار.
- PostgreSQL به‌عنوان مرجع مرکزی هدف، با مهاجرت تدریجی از Firebase.
- ایجاد پنل وب جداگانه برای Platform، Tenant و Building administration.

## تصمیم‌ها و ترجیحات کاربر

- پنل وب باید در پوشه‌ای جداگانه از Android APP ساخته شود.
- نام پوشه فعلی پنل وب: `p-home-web`.
- کاربر خواسته برنامه را «بر اساس سند» استارت کند و پس از اتمام هر مرحله، مراحل را آپدیت کند.
- هر زمان پروژه P-Home انتخاب است، Jira P-Home استفاده شود و هرگز Jira PEMS جایگزین نشود.
- Jira P-Home تأییدشده: `https://atapems.atlassian.net`, project `TC`.
- Board/backlog P-Home: `https://atapems.atlassian.net/jira/software/projects/TC/boards/2/backlog` (جلسه/redirect queryها در repo ذخیره نشوند).
- کارهای باقیمانده در پوشه doc مستند شوند.
- کاربر خواسته یک فایل مموری ساخته شود تا موارد یادگرفته‌شده در آن ثبت شود.

## وضعیت پروژه

- سند اصلی در [P-Home_Technical_Implementation_Blueprint_v1.0_FA.md](/D:/project's/P-Home/doc/P-Home_Technical_Implementation_Blueprint_v1.0_FA.md) قرار دارد.
- Android source استخراج‌شده در [Android APP/source](/D:/project's/P-Home/Android%20APP/source) قرار دارد.
- پنل Next.js در [p-home-web](/D:/project's/P-Home/p-home-web) قرار دارد.
- برنامه کارهای باقیمانده در [P-Home_Remaining_Work_Plan_FA.md](/D:/project's/P-Home/doc/P-Home_Remaining_Work_Plan_FA.md) قرار دارد.
- گزارش M0 در [P-Home_M0_Discovery_Report_FA.md](/D:/project's/P-Home/doc/P-Home_M0_Discovery_Report_FA.md) قرار دارد.
- وضعیت مراحل در [P-Home_Phase_Status_FA.md](/D:/project's/P-Home/doc/P-Home_Phase_Status_FA.md) نگهداری می‌شود.

## وضعیت فازها

- M0: در حال اجرا و برای Gate نهایی مسدود.
- M1 تا M4 و M7 تا M8: مسدود تا تکمیل پیش‌نیازها.
- M5: ممیزی/validation در حال انجام؛ Outbox جزئی Room اضافه شده است.
- M6: Prototype پنل وجود دارد؛ Backend/auth/authorization واقعی باقی است.

## یافته‌های ثبت‌شده

- Android از Kotlin/Jetpack Compose/Room و Firebase استفاده می‌کند.
- Room Outbox و migration نسخه ۱۴ به کد Android اضافه شده‌اند.
- `firebase-blueprint.json` شامل ۲۲ Entity پیشنهادی است.
- Rules منبع شامل ۳۹ مسیر match شناسایی شده است.
- build تولیدی پلتفرم Next.js قبلاً موفق بوده است.
- Backend ASP.NET Core واقعی و PostgreSQL اجرایی در workspace فعلی دیده نشده‌اند.
- Android SDK روی درایو D نصب و پیکربندی شده است: `D:\Android\sdk`.
- Android 36 و 36.1 و Build Tools 36.0.0/36.1.0 نصب و توسط Gradle تأیید شدند.
- compileDebugKotlin پروژه Android با موفقیت اجرا شد (`BUILD SUCCESSFUL`).
- Room schema export نسخه ۱۴ در workspace موجود است و ۲۰ table را فهرست می‌کند.
- Android Studio برای compile الزامی نبود و محیط اصلی توسعه VS Code/Gradle CLI حفظ شد.
- Firebase CLI و Google Cloud SDK روی حساب مجاز احراز شدند و پروژه `gen-lang-client-0951821590` قابل مشاهده است.
- Export رسمی GCS مسدود شد زیرا billing پروژه غیرفعال است.
- راهکار جایگزین read-only Firestore REST موفق شد؛ snapshot در `export/firestore-rest-snapshot.json` ساخته شد.
- snapshot فعلی ۲ root collection (`managers`, `residents`) و ۵ document گزارش می‌کند.
- Rules deployed named database دریافت و در `export/deployed-firestore.rules` استخراج شد.
- پنل `p-home-web` به Frontend کامل‌تر با shell مشترک، ورود نمایشی، صفحات مدیریتی و CRUD local تبدیل شد.
- build و routeهای اصلی `/`, `/login`, `/tenants`, `/buildings`, `/identity`, `/subscriptions`, `/audit` تأیید شدند.
- M1 local foundation پیاده شد: ASP.NET Core 10، EF/Npgsql، PostgreSQL Compose، health endpoints و تست‌های پایه.
- Docker Desktop و daemon start شدند؛ PostgreSQL dev healthy و API `/health/ready` 200 شد.
- CI foundation workflow برای API و Web اضافه شد.
- M2 foundation پیاده شد: جدول‌های tenants/users/buildings، RLS برای users/buildings و role `phome_app`.
- Tenant header/context در API و set_config برای session parameter پیاده شد.
- تست مستقیم RLS Tenant A فقط Building A را دید و Building B را نشان نداد.
- API دو Tenant پاسخ‌های جداگانه داشت.
- RBAC واقعی و تست خودکار cross-tenant در CI هنوز باقی است.

## منابع و مسیرها

- Firebase exports مورد انتظار: `D:\project's\P-Home\export`
- Android Studio: `C:\Program Files\Android\Android Studio`
- محل‌های رایج SDK بررسی‌شده: AppData، `C:\Android\Sdk` و متغیرهای محیطی.

## Blockerهای فعلی

- Storage Export/list و Export رسمی GCS هنوز تأیید نشده‌اند.
- Room schema export و نمونه دیتابیس بی‌نام‌سازی‌شده در workspace تأیید نشده‌اند.
- Android SDK/SDK Manager نصب و compile شده تأیید شده است.
- Room schema export نسخه ۱۴ موجود است؛ Firebase REST snapshot جایگزین رسمی Export نیست.
- دسترسی واقعی به Storage و وضعیت Users کامل هنوز تأیید نشده است.
- تصمیم‌های مالی، Tenant، نقش‌ها و میزبانی هنوز به‌صورت عملیاتی تأیید نشده‌اند.

## دستورات و ترجیحات کاری

- تغییرات production روی Firebase، دیتابیس یا سرور بدون مجوز مستقل انجام نشود.
- Secretها یا کلیدهای خصوصی در مموری، سندها یا گفت‌گو ذخیره نشود.
- پس از اتمام هر مرحله، وضعیت مراحل و گزارش خروجی مرحله به‌روز شود.
- پنل وب در پوشه جداگانه از Android APP نگهداری شود.
- نتایج build/test باید واقعاً اجرا شوند؛ گزارش موفقیت بدون اجرای اعتبارسنجی ثبت نشود.

## قالب یادداشت آینده

هر مورد یادگرفته‌شده جدید با تاریخ، منبع، سطح اطمینان و نوع اطلاعات ثبت شود:

- تاریخ:
- موضوع:
- اطلاعات:
- منبع/تأیید:
- سطح اطمینان:
- اثر روی مراحل:

## یادداشت‌های کاربر

- کاربر در فارسی تعاملی می‌کند.
- کاربر می‌خواهد کارها را عملاً شروع کند، نه فقط برنامه پیشنهاد دهد.
- کاربر خواسته بعد از هر مرحله، مراحل را آپدیت کنم.
- کاربر خواسته یادگیری‌های آینده در همین فایل یادداشت شوند.
- کاربر تأیید کرده Firestore Export، Storage Export/list، Rules deployed، Room schema export یا نمونه Room DB بی‌نام‌سازی‌شده‌ای در اختیار ندارد.
- Firebase CLI روی حساب saberahmadi361@gmail.com احراز شد و پروژه `gen-lang-client-0951821590` قابل مشاهده است.
- Google Cloud SDK نصب و احراز شد؛ پروژه فعال این حساب روی پروژه P-Home تنظیم شد.
- یک تلاش ایجاد bucket `phome-firestore-export` و Export Firestore انجام شد اما به دلیل `billing account ... state absent` و `BILLING_DISABLED` مسدود شد.
