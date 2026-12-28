package com.example.data.sync

import org.json.JSONObject
import java.util.Locale

enum class DiagnosticCheckStatus { PASSED, WARNING, FAILED }

data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val status: DiagnosticCheckStatus,
    val detail: String,
    val latencyMs: Long? = null,
    val remediationHint: String? = null
)

data class ParsedSyncErrorDetail(
    val code: String,
    val path: String,
    val collectionLabel: String,
    val operation: String,
    val userFriendlyTitle: String,
    val userFriendlyCause: String,
    val remediationAction: String,
    val rawTechnicalError: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class DeviceConnectivitySnapshot(
    val isConnected: Boolean,
    val hasInternetCapability: Boolean,
    val isInternetValidated: Boolean,
    val transportLabel: String,
    val isVpnActive: Boolean
)

data class NetworkDiagnosticReport(
    val runAtTimestamp: Long = System.currentTimeMillis(),
    val overallHealthy: Boolean,
    val networkConnected: Boolean,
    val internetValidated: Boolean,
    val transportLabel: String,
    val cloudAuthSignedIn: Boolean,
    val cloudAccountLabel: String?,
    val cloudUserId: String?,
    val firestoreReachable: Boolean,
    val firestoreLatencyMs: Long?,
    val buildingCloudAccessible: Boolean,
    val membershipAclStatus: String,
    val pendingJoinRequestStatus: String?,
    val unsyncedLocalRecords: Int,
    val localRelayOnline: Boolean,
    val checks: List<DiagnosticCheckItem>,
    val parsedSyncErrors: List<ParsedSyncErrorDetail>
)

object SyncErrorParser {

    fun parse(rawError: String, timestamp: Long = System.currentTimeMillis()): ParsedSyncErrorDetail {
        val trimmed = rawError.trim()
        var code = ""
        var path = ""
        var op = ""
        var rawMsg = trimmed

        if (trimmed.startsWith("{")) {
            runCatching {
                val json = JSONObject(trimmed)
                rawMsg = json.optString("error", trimmed)
                code = json.optString("firestoreCode", "")
                path = json.optString("path", "")
                op = json.optString("operationType", "")
            }
        }

        if (code.isBlank()) {
            val upper = rawMsg.uppercase(Locale.US)
            code = when {
                "ERROR 403" in upper || "IDENTITYTOOLKIT" in upper || "VERIFYASSERTION" in upper ||
                    ("FORBIDDEN" in upper && ("<HTML" in upper || "<!DOCTYPE" in upper)) ||
                    "JSON CONVERSION FAILED" in upper -> "FORBIDDEN_403"
                "PERMISSION_DENIED" in upper || "INSUFFICIENT PERMISSIONS" in upper -> "PERMISSION_DENIED"
                "UNAUTHENTICATED" in upper || "AUTH_REQUIRED" in upper -> "UNAUTHENTICATED"
                "UNAVAILABLE" in upper || "UNABLE TO RESOLVE HOST" in upper || "NETWORK" in upper -> "UNAVAILABLE"
                "DEADLINE_EXCEEDED" in upper || "TIMEOUT" in upper -> "DEADLINE_EXCEEDED"
                "FAILED_PRECONDITION" in upper -> "FAILED_PRECONDITION"
                "NOT_FOUND" in upper -> "NOT_FOUND"
                "RESOURCE_EXHAUSTED" in upper -> "RESOURCE_EXHAUSTED"
                else -> "SYNC_ERROR"
            }
        }

        val collectionLabel = translatePathToPersian(path)
        val opLabel = when (op.lowercase(Locale.US)) {
            "write", "create", "update" -> "ارسال / ذخیره"
            "read", "get", "list" -> "دریافت از سرور"
            "delete" -> "حذف"
            else -> "همگام‌سازی"
        }

        val (title, cause, fix) = when (code) {
            "FORBIDDEN_403" -> Triple(
                "مسدودیت دسترسی ۴۰۳ به سرویس احراز هویت گوگل",
                "سرور گوگل (Identity Toolkit) صفحه خطای ۴۰۳ برگرداند؛ این حالت معمولاً به‌دلیل محدودیت IP منطقه‌ای (نبود VPN) یا محدودیت کلید API رخ می‌دهد.",
                "یک VPN پایدار روشن کنید و دوباره با حساب Gmail وارد شوید. در صورت ادامه خطا، تطابق SHA-1 در تنظیمات Firebase را بررسی نمایید."
            )
            "PERMISSION_DENIED" -> Triple(
                "عدم مجوز دسترسی در بخش «$collectionLabel»",
                "سرور فایربیس اجازه $opLabel را به این حساب کاربری نداد (ممکن است هنوز عضویت شما توسط مدیر تأیید نشده باشد یا لیست اعضای سند به‌روز نباشد).",
                "روی گوشی مدیر دکمه «همگام‌سازی یکپارچه» یا «تأیید عضویت» را بزنید و در این گوشی دوباره با کد دعوت یا بازیابی حساب گوگل بررسی کنید."
            )
            "UNAUTHENTICATED" -> Triple(
                "نشست ابری منقضی یا واردنشده در «$collectionLabel»",
                "توکن ورود گوگل روی دستگاه معتبر نیست یا هنوز با حساب گوگل وارد نشده‌اید.",
                "از بخش تنظیمات امنیتی یا صفحه ورود، دکمه «ورود با حساب گوگل» را بزنید."
            )
            "UNAVAILABLE" -> Triple(
                "عدم دسترسی شبکه به سرور فایربیس در «$collectionLabel»",
                "ارتباط اینترنت قطع است یا دسترسی به سرورهای ابری گوگل (Firestore) با اختلال مواجه شده است.",
                "اتصال Wi-Fi یا داده موبایل را بررسی کنید و در صورت محدودیت شبکه، DNS/VPN را چک کرده و دوباره تست بگیرید."
            )
            "DEADLINE_EXCEEDED" -> Triple(
                "اتمام زمان پاسخ سرور (Timeout) در «$collectionLabel»",
                "سرعت شبکه بسیار پایین است و پاسخ سرور فایربیس در زمان مجاز دریافت نشد.",
                "در وضعیت اینترنت پایدارتر دوباره دکمه همگام‌سازی را بزنید."
            )
            "FAILED_PRECONDITION" -> Triple(
                "پیش‌نیاز ابری یا اندیس پرس‌وجو در «$collectionLabel» آماده نیست",
                "ساختار داده‌ای مورد انتظار سرور یا توکن دعوت هنوز تکمیل نشده است.",
                "از گوشی مدیر یک‌بار همگام‌سازی کامل را اجرا کنید تا داده‌های پایه ساختمان در کلود ثبت شوند."
            )
            "NOT_FOUND" -> Triple(
                "سند «$collectionLabel» روی سرور یافت نشد",
                "اطلاعات این ساختمان یا بخش هنوز به کلود ارسال نشده یا شناسه ساختمان ناهمخوان است.",
                "روی گوشی اول همگام‌سازی را اجرا کنید و روی گوشی دوم گزینه «بازیابی ساختمان از حساب گوگل» را بزنید."
            )
            "RESOURCE_EXHAUSTED" -> Triple(
                "ترافیک یا سهمیه موقت سرور در «$collectionLabel» تکمیل شده است",
                "تعداد درخواست‌های ارسالی در بازه کوتاه از سقف مجاز فراتر رفته است.",
                "چند دقیقه صبر کنید و سپس دوباره همگام‌سازی را اجرا نمایید."
            )
            else -> Triple(
                "خطای همگام‌سازی در «$collectionLabel»",
                rawMsg.ifBlank { "خطای پیش‌بینی‌نشده هنگام ارتباط با سرور رخ داد." },
                "ابزار تشخیص شبکه را اجرا کنید و اتصال اینترنت و حساب گوگل را بررسی نمایید."
            )
        }

        return ParsedSyncErrorDetail(
            code = code,
            path = path.ifBlank { "عمومی" },
            collectionLabel = collectionLabel,
            operation = opLabel,
            userFriendlyTitle = title,
            userFriendlyCause = cause,
            remediationAction = fix,
            rawTechnicalError = rawMsg,
            timestamp = timestamp
        )
    }

    private fun translatePathToPersian(path: String): String {
        val lower = path.lowercase(Locale.US)
        return when {
            "join_requests" in lower -> "درخواست‌های عضویت"
            "building_invites" in lower -> "کدهای دعوت ابری"
            "payments" in lower -> "فیش‌های پرداختی"
            "expenses" in lower -> "اسناد هزینه"
            "tickets" in lower -> "تیکت‌ها و خرابی‌ها"
            "repair_orders" in lower -> "سفارش‌های تعمیر"
            "announcements" in lower -> "اطلاعیه‌ها"
            "visitor_logs" in lower -> "تردد مراجعان"
            "residents" in lower -> "مشخصات ساکنان"
            "units" in lower -> "واحدهای ساختمان"
            "technicians" in lower -> "شبکه تعمیرکاران"
            "service_offers" in lower -> "تابلو تخفیف سرویس‌کاران"
            "scheduled_services" in lower -> "سرویس‌های دوره‌ای"
            "managers" in lower -> "مدیران ساختمان"
            "charge_rules" in lower -> "قوانین شارژ"
            "financial_periods" in lower -> "دوره‌های مالی"
            "buildings" in lower -> "اطلاعات پایه ساختمان"
            else -> "سرور ابری"
        }
    }
}
