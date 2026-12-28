package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.dao.BuildingDao
import com.example.data.dao.VisitorLogDao
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.example.util.unwrapFirestoreException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NetworkDiagnosticsEngine {

    fun inspectDeviceConnectivity(context: Context): DeviceConnectivitySnapshot {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            val baseTransport = when {
                caps == null -> "بدون اتصال"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "داده موبایل"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "اترنت"
                else -> "شبکه فعال"
            }
            val transportLabel = if (isVpn && baseTransport != "بدون اتصال") "$baseTransport + VPN" else baseTransport
            DeviceConnectivitySnapshot(
                isConnected = network != null && caps != null,
                hasInternetCapability = hasInternet,
                isInternetValidated = isValidated,
                transportLabel = transportLabel,
                isVpnActive = isVpn
            )
        } catch (_: Throwable) {
            DeviceConnectivitySnapshot(
                isConnected = false,
                hasInternetCapability = false,
                isInternetValidated = false,
                transportLabel = "نامشخص",
                isVpnActive = false
            )
        }
    }

    suspend fun runFullDiagnostics(
        context: Context,
        buildingId: String,
        firestore: FirebaseFirestore?,
        buildingDao: BuildingDao,
        visitorLogDao: VisitorLogDao,
        relay: StoreAndForwardRelay,
        authPreferences: AuthPreferences?,
        uidOverride: String? = null,
        existingErrors: List<String> = emptyList()
    ): NetworkDiagnosticReport {
        val checks = mutableListOf<DiagnosticCheckItem>()
        val collectedErrors = existingErrors.map { SyncErrorParser.parse(it) }.toMutableList()

        // 1. Device Network & Internet Validation
        val net = inspectDeviceConnectivity(context)
        val netStatus = when {
            !net.isConnected || !net.hasInternetCapability -> DiagnosticCheckStatus.FAILED
            !net.isInternetValidated -> DiagnosticCheckStatus.WARNING
            else -> DiagnosticCheckStatus.PASSED
        }
        checks += DiagnosticCheckItem(
            id = "device_network",
            title = "اتصال اینترنت و شبکه دستگاه",
            status = netStatus,
            detail = when (netStatus) {
                DiagnosticCheckStatus.PASSED -> "متصل و تأییدشده از طریق ${net.transportLabel}"
                DiagnosticCheckStatus.WARNING -> "شبکه (${net.transportLabel}) متصل است ولی دسترسی واقعی اینترنت تأیید نشد"
                DiagnosticCheckStatus.FAILED -> "هیچ اتصال شبکه‌ای روی دستگاه برقرار نیست"
            },
            remediationHint = when (netStatus) {
                DiagnosticCheckStatus.FAILED -> "Wi-Fi یا داده موبایل را روشن کنید."
                DiagnosticCheckStatus.WARNING -> "احراز هویت وای‌فای (Captive Portal)، DNS یا وضعیت VPN را بررسی کنید."
                else -> null
            }
        )

        // 2. Local Relay & Offline Queue
        val isRelayOnline = relay.isManagerOnline.value
        val unsyncedCount = runCatching { visitorLogDao.getUnsyncedVisitorLogs().size }.getOrDefault(0)
        checks += DiagnosticCheckItem(
            id = "local_relay",
            title = "حالت آنلاین رله و صف آفلاین",
            status = if (!isRelayOnline) DiagnosticCheckStatus.WARNING else DiagnosticCheckStatus.PASSED,
            detail = if (isRelayOnline) {
                "حالت آنلاین فعال • $unsyncedCount رکورد در صف ارسال"
            } else {
                "شبیه‌ساز قطعی شبکه (آفلاین) فعال است • $unsyncedCount رکورد منتظر ارسال"
            },
            remediationHint = if (!isRelayOnline) "برای ارسال خودکار صف به سرور، کلید آفلاین در داشبورد همگام‌سازی را روشن کنید." else null
        )

        // 3. Firebase Auth Session
        val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        val uid = uidOverride?.takeIf { it.isNotBlank() } ?: authUser?.uid.orEmpty()
        val accountLabel = authUser?.email?.takeIf { it.isNotBlank() } ?: authUser?.displayName
        val isSignedIn = uid.isNotBlank()
        checks += DiagnosticCheckItem(
            id = "firebase_auth",
            title = "نشست ابری حساب گوگل (Firebase Auth)",
            status = if (isSignedIn) DiagnosticCheckStatus.PASSED else DiagnosticCheckStatus.FAILED,
            detail = if (isSignedIn) {
                "واردشده با ${accountLabel ?: "حساب گوگل"} (شناسه: ${uid.take(8)}…)"
            } else {
                "حساب گوگل متصل نیست (برنامه در حالت محلی کار می‌کند)"
            },
            remediationHint = if (!isSignedIn) {
                if (!net.isVpnActive) {
                    "برای همگام‌سازی بین دو گوشی، با حساب گوگل وارد شوید (در صورت خطای ۴۰۳ هنگام ورود با Gmail، ابتدا VPN پایدار را روشن کنید)."
                } else {
                    "برای همگام‌سازی بین دو گوشی، با حساب گوگل وارد شوید."
                }
            } else null
        )

        // 4. Firestore Server Ping (Source.SERVER)
        var firestoreReachable = false
        var firestoreLatencyMs: Long? = null
        if (!isSignedIn) {
            checks += DiagnosticCheckItem(
                id = "firestore_ping",
                title = "ارتباط مستقیم با سرور ابری Firestore",
                status = DiagnosticCheckStatus.WARNING,
                detail = "به‌علت عدم ورود با حساب گوگل، تست زنده سرور انجام نشد.",
                remediationHint = "ابتدا با حساب گوگل وارد شوید تا پینگ سرور فایربیس اندازه‌گیری شود."
            )
        } else if (firestore == null) {
            checks += DiagnosticCheckItem(
                id = "firestore_ping",
                title = "ارتباط مستقیم با سرور ابری Firestore",
                status = DiagnosticCheckStatus.FAILED,
                detail = "کلاینت Firebase Firestore مقداردهی نشده است.",
                remediationHint = "اپلیکیشن را ببندید و دوباره باز کنید یا اتصال Google Play Services را بررسی کنید."
            )
        } else {
            val startedNs = System.nanoTime()
            try {
                firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                    .whereArrayContains("memberUids", uid)
                    .limit(1)
                    .get(Source.SERVER)
                    .awaitTask()
                firestoreLatencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
                firestoreReachable = true
                checks += DiagnosticCheckItem(
                    id = "firestore_ping",
                    title = "ارتباط مستقیم با سرور ابری Firestore",
                    status = if (firestoreLatencyMs > 2500L) DiagnosticCheckStatus.WARNING else DiagnosticCheckStatus.PASSED,
                    detail = "سرور فایربیس در دسترس است (زمان پاسخ: $firestoreLatencyMs میلی‌ثانیه)",
                    latencyMs = firestoreLatencyMs,
                    remediationHint = if (firestoreLatencyMs > 2500L) "پینگ سرور بالا است؛ همگام‌سازی ممکن است کندتر انجام شود." else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                firestoreLatencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
                val formatted = handleFirestoreError(e, OperationType.LIST, DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                val parsed = SyncErrorParser.parse(formatted)
                collectedErrors += parsed
                val fsCode = unwrapFirestoreException(e)?.code
                checks += DiagnosticCheckItem(
                    id = "firestore_ping",
                    title = "ارتباط مستقیم با سرور ابری Firestore",
                    status = DiagnosticCheckStatus.FAILED,
                    detail = "${parsed.userFriendlyTitle} (${fsCode?.name ?: e::class.simpleName})",
                    latencyMs = firestoreLatencyMs,
                    remediationHint = parsed.remediationAction
                )
            }
        }

        // 5. Building Document & Cross-Device Membership / Join Request Check
        var buildingCloudAccessible = false
        var aclStatus = "UNCHECKED"
        var pendingJoinStatus: String? = null
        val activeBuildingId = buildingId.ifBlank { runCatching { buildingDao.getPrimaryBuilding()?.id.orEmpty() }.getOrDefault("") }
        if (activeBuildingId.isBlank()) {
            aclStatus = "NO_LOCAL_BUILDING"
            checks += DiagnosticCheckItem(
                id = "building_acl",
                title = "دسترسی ابری به ساختمان و عضویت",
                status = DiagnosticCheckStatus.WARNING,
                detail = "هنوز ساختمانی روی این دستگاه ثبت یا بازیابی نشده است.",
                remediationHint = "از دکمه «بازیابی از حساب گوگل» یا «عضویت با کد/لینک دعوت» استفاده کنید."
            )
        } else if (firestore != null && isSignedIn && firestoreReachable) {
            try {
                val bSnap = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                    .document(activeBuildingId)
                    .get(Source.SERVER)
                    .awaitTask()
                if (bSnap.exists()) {
                    val ownerId = bSnap.getString("ownerId").orEmpty()
                    val managers = (bSnap.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val members = (bSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    buildingCloudAccessible = (uid == ownerId || uid in managers || uid in members)
                    aclStatus = when {
                        uid == ownerId || uid in managers -> "MANAGER"
                        uid in members -> "MEMBER"
                        else -> "NOT_MEMBER"
                    }
                    checks += DiagnosticCheckItem(
                        id = "building_acl",
                        title = "دسترسی ابری به ساختمان و عضویت",
                        status = if (buildingCloudAccessible) DiagnosticCheckStatus.PASSED else DiagnosticCheckStatus.WARNING,
                        detail = when (aclStatus) {
                            "MANAGER" -> "دسترسی مدیر تأیید شده روی ساختمان ($activeBuildingId) • ${members.size} عضو متصل"
                            "MEMBER" -> "عضویت ساکن/تکنسین تأیید شده روی سرور • آماده همگام‌سازی"
                            else -> "حساب شما هنوز در لیست اعضای مجاز ساختمان نیست"
                        },
                        remediationHint = if (!buildingCloudAccessible) "درخواست عضویت را از مدیر پیگیری کنید." else null
                    )
                } else {
                    aclStatus = "NOT_FOUND"
                    checks += DiagnosticCheckItem(
                        id = "building_acl",
                        title = "دسترسی ابری به ساختمان و عضویت",
                        status = DiagnosticCheckStatus.WARNING,
                        detail = "سند ساختمان روی سرور یافت نشد یا هنوز مجوز خواندن برای شما صادر نشده است.",
                        remediationHint = "روی گوشی مدیر همگام‌سازی ابری را اجرا کنید و مطمئن شوید درخواست عضویت شما تأیید شده است."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fsCode = unwrapFirestoreException(e)?.code
                if (fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    val req = CloudJoinRequestHelper.checkOwnJoinRequestStatus(firestore, activeBuildingId, uid)
                    pendingJoinStatus = req?.status
                    aclStatus = req?.status ?: "PERMISSION_DENIED"
                    val (st, msg, hint) = when {
                        req?.status.equals("PENDING", ignoreCase = true) -> Triple(
                            DiagnosticCheckStatus.WARNING,
                            "درخواست عضویت واحد ${req?.unitNumber ?: ""} ثبت شده و در انتظار تأیید مدیر روی گوشی اول است.",
                            "از مدیر ساختمان بخواهید در تب واحدها یا مدیریت ساختمان درخواست عضویت شما را تأیید کند."
                        )
                        req?.status.equals("REJECTED", ignoreCase = true) -> Triple(
                            DiagnosticCheckStatus.FAILED,
                            "درخواست عضویت توسط مدیر رد شده است.",
                            "برای دریافت لینک دعوت جدید با مدیر ساختمان تماس بگیرید."
                        )
                        else -> {
                            collectedErrors += SyncErrorParser.parse(
                                handleFirestoreError(e, OperationType.GET, "buildings/$activeBuildingId")
                            )
                            Triple(
                                DiagnosticCheckStatus.FAILED,
                                "عدم دسترسی به ساختمان (PERMISSION_DENIED)؛ حساب این گوشی در اعضای مجتمع ثبت نشده است.",
                                "اگر با ایمیل دیگری غیر از مدیر وارد شده‌اید، با کد دعوت QR یا لینک مدیر درخواست عضویت بفرستید."
                            )
                        }
                    }
                    checks += DiagnosticCheckItem(
                        id = "building_acl",
                        title = "دسترسی ابری به ساختمان و عضویت",
                        status = st,
                        detail = msg,
                        remediationHint = hint
                    )
                } else {
                    val parsed = SyncErrorParser.parse(
                        handleFirestoreError(e, OperationType.GET, "buildings/$activeBuildingId")
                    )
                    collectedErrors += parsed
                    checks += DiagnosticCheckItem(
                        id = "building_acl",
                        title = "دسترسی ابری به ساختمان و عضویت",
                        status = DiagnosticCheckStatus.FAILED,
                        detail = parsed.userFriendlyTitle,
                        remediationHint = parsed.remediationAction
                    )
                }
            }
        }

        // 6. Pending Draft Queue Check
        val draft = authPreferences?.getPendingCloudJoinRequest()
        if (draft != null) {
            checks += DiagnosticCheckItem(
                id = "pending_join_draft",
                title = "درخواست عضویت در صف ارسال",
                status = DiagnosticCheckStatus.WARNING,
                detail = "درخواست عضویت واحد ${draft.unitNumber} برای ساختمان ${draft.buildingId} هنوز به سرور نرسیده است.",
                remediationHint = "با اتصال اینترنت و ورود گوگل، همگام‌سازی را بزنید تا درخواست ارسال شود."
            )
        }

        val overallHealthy = checks.none { it.status == DiagnosticCheckStatus.FAILED } &&
            net.isConnected && isSignedIn && firestoreReachable && buildingCloudAccessible

        return NetworkDiagnosticReport(
            overallHealthy = overallHealthy,
            networkConnected = net.isConnected && net.hasInternetCapability,
            internetValidated = net.isInternetValidated,
            transportLabel = net.transportLabel,
            cloudAuthSignedIn = isSignedIn,
            cloudAccountLabel = accountLabel,
            cloudUserId = uid.ifBlank { null },
            firestoreReachable = firestoreReachable,
            firestoreLatencyMs = firestoreLatencyMs,
            buildingCloudAccessible = buildingCloudAccessible,
            membershipAclStatus = aclStatus,
            pendingJoinRequestStatus = pendingJoinStatus,
            unsyncedLocalRecords = unsyncedCount,
            localRelayOnline = isRelayOnline,
            checks = checks,
            parsedSyncErrors = collectedErrors.distinctBy { "${it.code}|${it.path}|${it.userFriendlyTitle}" }
        )
    }

    fun formatShareableReport(report: NetworkDiagnosticReport, buildingName: String): String {
        val formatter = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault())
        return buildString {
            appendLine("=== گزارش تشخیص شبکه و اتصال ابری P-Home ===")
            if (buildingName.isNotBlank()) appendLine("ساختمان: $buildingName")
            appendLine("زمان بررسی: ${formatter.format(Date(report.runAtTimestamp))}")
            appendLine("وضعیت کلی: ${if (report.overallHealthy) "سالم و متصل" else "نیازمند بررسی"}")
            appendLine("شبکه دستگاه: ${report.transportLabel} (اینترنت تأییدشده: ${if (report.internetValidated) "بله" else "خیر"})")
            appendLine("حساب گوگل: ${report.cloudAccountLabel ?: "متصل نیست"}")
            appendLine("پینگ سرور Firestore: ${report.firestoreLatencyMs?.let { "$it ms" } ?: "ناموفق"}")
            appendLine("وضعیت دسترسی عضویت: ${report.membershipAclStatus}")
            appendLine("رکوردهای منتظر ارسال: ${report.unsyncedLocalRecords}")
            appendLine()
            appendLine("--- جزئیات تست‌ها ---")
            report.checks.forEach { item ->
                val mark = when (item.status) {
                    DiagnosticCheckStatus.PASSED -> "[موفق]"
                    DiagnosticCheckStatus.WARNING -> "[هشدار]"
                    DiagnosticCheckStatus.FAILED -> "[خطا]"
                }
                appendLine("$mark ${item.title}: ${item.detail}")
                item.remediationHint?.let { appendLine("   راه‌حل: $it") }
            }
            if (report.parsedSyncErrors.isNotEmpty()) {
                appendLine()
                appendLine("--- خطاهای همگام‌سازی ---")
                report.parsedSyncErrors.forEach { err ->
                    appendLine("• [${err.code}] ${err.userFriendlyTitle}")
                    appendLine("  مسیر: ${err.path} (${err.operation})")
                    appendLine("  علت: ${err.userFriendlyCause}")
                    appendLine("  اقدام پیشنهادی: ${err.remediationAction}")
                }
            }
        }
    }
}
