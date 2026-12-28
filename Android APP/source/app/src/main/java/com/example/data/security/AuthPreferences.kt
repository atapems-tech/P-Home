package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.viewmodel.UserRole

class AuthPreferences(val context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        "building_manager_auth_prefs",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_LOGGED_IN_ROLE = "logged_in_role"
        private const val KEY_LOGGED_IN_UNIT_ID = "logged_in_unit_id"
        private const val KEY_LOGGED_IN_TECHNICIAN_ID = "logged_in_technician_id"
        private const val KEY_AUTH_MODE = "auth_mode"

        private const val KEY_LEGACY_MANAGER_PASSWORD = "manager_password"
        private const val KEY_MANAGER_PASS_HASH = "manager_pass_hash_v2"
        private const val KEY_MANAGER_FIRST_LOGIN_DONE = "manager_first_login_done"

        private const val KEY_LEGACY_TECHNICIAN_PASSWORD = "technician_password"
        private const val KEY_TECHNICIAN_PASS_HASH = "technician_pass_hash_v2"
        private const val KEY_TECHNICIAN_FIRST_LOGIN_DONE = "technician_first_login_done"

        private const val PREFIX_LEGACY_RESIDENT_PASS = "resident_pass_"
        private const val PREFIX_RESIDENT_PASS_HASH = "resident_pass_hash_v2_"
        private const val PREFIX_RESIDENT_FIRST_LOGIN = "resident_first_login_"
        private const val PREFIX_RESIDENT_QR_ACTIVATED = "resident_qr_activated_"

        private const val PREFIX_ATTEMPTS = "auth_fail_count_"
        private const val PREFIX_LOCKOUT_UNTIL = "auth_lockout_until_"

        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_BIOMETRIC_DASHBOARD_LOCK_ENABLED = "biometric_dashboard_lock_enabled"
        private const val KEY_LAST_BIOMETRIC_AUTH_TIME = "last_biometric_auth_time"
        private const val KEY_LAST_AUTH_SUCCESS_TIME = "last_auth_success_time"
        private const val KEY_DARK_THEME_ENABLED = "dark_theme_enabled"
        private const val KEY_BUILDING_SETUP_COMPLETED = "building_setup_completed"
        private const val KEY_TECH_LIVE_GPS_SHARING = "tech_live_gps_sharing_enabled"
        private const val KEY_TECH_MISSION_ONLY_GPS = "tech_mission_only_gps_enabled"
        private const val KEY_PREFERRED_MAP_LAYER = "preferred_map_layer"

        private const val PREFIX_JOIN_APPLICANT_UID = "join_applicant_uid_"
        private const val KEY_PENDING_JOIN_BLD_ID = "pending_join_building_id"
        private const val KEY_PENDING_JOIN_TOKEN = "pending_join_invite_token"
        private const val KEY_PENDING_JOIN_NAME = "pending_join_name"
        private const val KEY_PENDING_JOIN_PHONE = "pending_join_phone"
        private const val KEY_PENDING_JOIN_UNIT_NO = "pending_join_unit_number"
        private const val KEY_PENDING_JOIN_UNIT_ID = "pending_join_unit_id"
        private const val KEY_PENDING_JOIN_ROLE = "pending_join_role"
        private const val KEY_NOTIFIED_PENDING_UNIT_KEYS = "notified_pending_unit_keys"
        private const val KEY_NOTIFIED_ANNOUNCEMENT_KEYS = "notified_announcement_keys"
        private const val KEY_NOTIFIED_POLL_IDS = "notified_poll_ids"
        private const val KEY_NOTIFIED_DIRECT_MESSAGE_IDS = "notified_direct_message_ids"
        private const val KEY_NOTIFIED_DUE_REMINDER_MONTH_KEYS = "notified_due_reminder_month_keys"
        private const val KEY_ACTIVE_BUILDING_ID = "active_building_id"
        private const val KEY_THEME_MODE = "ui_theme_mode"
        private const val KEY_ACCENT_PALETTE = "ui_accent_palette"
        private const val KEY_GLASS_INTENSITY = "ui_glass_intensity"
        private const val KEY_TEXT_SCALE_PRESET = "ui_text_scale_preset"
        private const val KEY_ANIMATIONS_ENABLED = "ui_animations_enabled"
        private const val KEY_BACKGROUND_IMAGE_PATH = "ui_local_background_image_path"
        private const val KEY_BACKGROUND_BLUR_DP = "ui_local_background_blur_dp"

        const val AUTH_MODE_GOOGLE = "GOOGLE"
        const val AUTH_MODE_LOCAL = "LOCAL"

        const val DEFAULT_INITIAL_PASSWORD = "1234"
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L
    }

    // --- Session state ---
    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    fun getAuthMode(): String {
        return prefs.getString(KEY_AUTH_MODE, AUTH_MODE_GOOGLE) ?: AUTH_MODE_GOOGLE
    }

    fun isLocalAuthMode(): Boolean = isLoggedIn() && getAuthMode() == AUTH_MODE_LOCAL

    fun getLoggedInRole(): UserRole {
        val roleStr = prefs.getString(KEY_LOGGED_IN_ROLE, UserRole.MANAGER.name)
        return try {
            UserRole.valueOf(roleStr ?: UserRole.MANAGER.name)
        } catch (_: Exception) {
            UserRole.MANAGER
        }
    }

    fun getLoggedInUnitId(): String = prefs.getString(KEY_LOGGED_IN_UNIT_ID, "") ?: ""

    fun getLoggedInTechnicianId(): String = prefs.getString(KEY_LOGGED_IN_TECHNICIAN_ID, "") ?: ""

    fun setLoggedInTechnicianId(techId: String) {
        prefs.edit().putString(KEY_LOGGED_IN_TECHNICIAN_ID, techId).apply()
    }

    fun saveSession(
        role: UserRole,
        unitId: String,
        technicianId: String? = null,
        authMode: String = AUTH_MODE_GOOGLE
    ) {
        val editor = prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_LOGGED_IN_ROLE, role.name)
            .putString(KEY_LOGGED_IN_UNIT_ID, unitId)
            .putString(KEY_AUTH_MODE, authMode)
            .putLong(KEY_LAST_AUTH_SUCCESS_TIME, System.currentTimeMillis())
        if (!technicianId.isNullOrBlank()) {
            editor.putString(KEY_LOGGED_IN_TECHNICIAN_ID, technicianId)
        }
        editor.apply()
    }

    fun clearSession() {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .remove(KEY_AUTH_MODE)
            .apply()
    }

    // --- Lockout & Brute-force Protection ---
    fun lockoutKey(role: UserRole, unitId: String = ""): String = when (role) {
        UserRole.MANAGER -> "mgr"
        UserRole.TECHNICIAN -> "tech"
        UserRole.RESIDENT -> "res_${unitId.ifBlank { "none" }}"
    }

    fun isLockedOut(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = prefs.getLong(PREFIX_LOCKOUT_UNTIL + key, 0L)
        if (until <= 0L) return false
        if (nowMs >= until) {
            resetLoginAttempts(key)
            return false
        }
        return true
    }

    fun getRemainingLockoutSeconds(key: String, nowMs: Long = System.currentTimeMillis()): Long {
        val until = prefs.getLong(PREFIX_LOCKOUT_UNTIL + key, 0L)
        val remainingMs = until - nowMs
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L) else 0L
    }

    fun getFailedAttemptsCount(key: String): Int = prefs.getInt(PREFIX_ATTEMPTS + key, 0)

    fun recordFailedLoginAttempt(key: String, nowMs: Long = System.currentTimeMillis()): Int {
        val nextCount = prefs.getInt(PREFIX_ATTEMPTS + key, 0) + 1
        val editor = prefs.edit().putInt(PREFIX_ATTEMPTS + key, nextCount)
        if (nextCount >= MAX_FAILED_ATTEMPTS) {
            editor.putLong(PREFIX_LOCKOUT_UNTIL + key, nowMs + LOCKOUT_DURATION_MS)
        }
        editor.apply()
        return nextCount
    }

    fun resetLoginAttempts(key: String) {
        prefs.edit()
            .remove(PREFIX_ATTEMPTS + key)
            .remove(PREFIX_LOCKOUT_UNTIL + key)
            .apply()
    }

    // --- Manager Authentication ---
    fun hasManagerPassword(): Boolean =
        !prefs.getString(KEY_MANAGER_PASS_HASH, null).isNullOrBlank() ||
            !prefs.getString(KEY_LEGACY_MANAGER_PASSWORD, null).isNullOrBlank()

    fun isManagerFirstLoginDone(): Boolean =
        hasManagerPassword() && prefs.getBoolean(KEY_MANAGER_FIRST_LOGIN_DONE, false)

    fun setManagerPassword(newPassword: String) {
        val sanitized = newPassword.trim()
        val encryptedHash = CryptoAndKeystoreHelper.encryptSensitiveValue(
            context,
            CryptoAndKeystoreHelper.hashPassword(sanitized)
        )
        prefs.edit()
            .putString(KEY_MANAGER_PASS_HASH, encryptedHash)
            .putBoolean(KEY_MANAGER_FIRST_LOGIN_DONE, true)
            .remove(KEY_LEGACY_MANAGER_PASSWORD)
            .apply()
        resetLoginAttempts(lockoutKey(UserRole.MANAGER))
    }

    fun verifyManagerPassword(password: String): Boolean {
        return verifyStoredOrDefaultPassword(
            hashKey = KEY_MANAGER_PASS_HASH,
            legacyKey = KEY_LEGACY_MANAGER_PASSWORD,
            enteredPassword = password,
            allowDefaultFallback = false
        )
    }

    // --- Technician Local Authentication ---
    fun isTechnicianFirstLoginDone(): Boolean = prefs.getBoolean(KEY_TECHNICIAN_FIRST_LOGIN_DONE, false)

    fun setTechnicianPassword(newPassword: String) {
        val sanitized = newPassword.trim()
        val encryptedHash = CryptoAndKeystoreHelper.encryptSensitiveValue(
            context,
            CryptoAndKeystoreHelper.hashPassword(sanitized)
        )
        prefs.edit()
            .putString(KEY_TECHNICIAN_PASS_HASH, encryptedHash)
            .putBoolean(KEY_TECHNICIAN_FIRST_LOGIN_DONE, true)
            .remove(KEY_LEGACY_TECHNICIAN_PASSWORD)
            .apply()
        resetLoginAttempts(lockoutKey(UserRole.TECHNICIAN))
    }

    fun verifyTechnicianPassword(password: String): Boolean {
        return verifyStoredOrDefaultPassword(
            hashKey = KEY_TECHNICIAN_PASS_HASH,
            legacyKey = KEY_LEGACY_TECHNICIAN_PASSWORD,
            enteredPassword = password
        )
    }

    fun resetTechnicianPassword() {
        prefs.edit()
            .remove(KEY_TECHNICIAN_PASS_HASH)
            .remove(KEY_LEGACY_TECHNICIAN_PASSWORD)
            .putBoolean(KEY_TECHNICIAN_FIRST_LOGIN_DONE, false)
            .apply()
        resetLoginAttempts(lockoutKey(UserRole.TECHNICIAN))
    }

    // --- Resident Authentication ---
    fun isResidentFirstLoginDone(unitId: String): Boolean {
        return prefs.getBoolean(PREFIX_RESIDENT_FIRST_LOGIN + unitId, false)
    }

    fun setResidentPassword(unitId: String, newPassword: String) {
        val sanitized = newPassword.trim()
        val encryptedHash = CryptoAndKeystoreHelper.encryptSensitiveValue(
            context,
            CryptoAndKeystoreHelper.hashPassword(sanitized)
        )
        prefs.edit()
            .putString(PREFIX_RESIDENT_PASS_HASH + unitId, encryptedHash)
            .putBoolean(PREFIX_RESIDENT_FIRST_LOGIN + unitId, true)
            .remove(PREFIX_LEGACY_RESIDENT_PASS + unitId)
            .apply()
        resetLoginAttempts(lockoutKey(UserRole.RESIDENT, unitId))
    }

    fun verifyResidentPassword(unitId: String, password: String): Boolean {
        return verifyStoredOrDefaultPassword(
            hashKey = PREFIX_RESIDENT_PASS_HASH + unitId,
            legacyKey = PREFIX_LEGACY_RESIDENT_PASS + unitId,
            enteredPassword = password
        )
    }

    fun resetResidentPassword(unitId: String) {
        if (unitId.isBlank()) return
        prefs.edit()
            .remove(PREFIX_RESIDENT_PASS_HASH + unitId)
            .remove(PREFIX_LEGACY_RESIDENT_PASS + unitId)
            .putBoolean(PREFIX_RESIDENT_FIRST_LOGIN + unitId, false)
            .apply()
        resetLoginAttempts(lockoutKey(UserRole.RESIDENT, unitId))
    }

    fun isResidentQrActivated(unitId: String): Boolean {
        return prefs.getBoolean(PREFIX_RESIDENT_QR_ACTIVATED + unitId, false)
    }

    fun setResidentQrActivated(unitId: String, activated: Boolean = true) {
        prefs.edit()
            .putBoolean(PREFIX_RESIDENT_QR_ACTIVATED + unitId, activated)
            .apply()
    }

    private fun verifyStoredOrDefaultPassword(
        hashKey: String,
        legacyKey: String,
        enteredPassword: String,
        allowDefaultFallback: Boolean = true
    ): Boolean {
        val trimmed = enteredPassword.trim()
        val encryptedStored = prefs.getString(hashKey, null)
        if (!encryptedStored.isNullOrBlank()) {
            val hash = CryptoAndKeystoreHelper.decryptSensitiveValue(context, encryptedStored)
            return if (!hash.isNullOrBlank()) {
                CryptoAndKeystoreHelper.verifyPasswordHash(trimmed, hash)
            } else {
                false
            }
        }
        val legacyPlain = prefs.getString(legacyKey, null)
        if (!legacyPlain.isNullOrBlank()) {
            // Migrate legacy plaintext entry into encrypted salted PBKDF2 hash
            val migrated = CryptoAndKeystoreHelper.encryptSensitiveValue(
                context,
                CryptoAndKeystoreHelper.hashPassword(legacyPlain)
            )
            prefs.edit()
                .putString(hashKey, migrated)
                .remove(legacyKey)
                .apply()
            return CryptoAndKeystoreHelper.constantTimeEquals(legacyPlain, trimmed)
        }
        return if (allowDefaultFallback) {
            CryptoAndKeystoreHelper.constantTimeEquals(DEFAULT_INITIAL_PASSWORD, trimmed)
        } else {
            false
        }
    }

    // --- Biometrics Preferences ---
    fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isBiometricDashboardLockEnabled(): Boolean =
        prefs.getBoolean(KEY_BIOMETRIC_DASHBOARD_LOCK_ENABLED, true)

    fun setBiometricDashboardLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_DASHBOARD_LOCK_ENABLED, enabled).apply()
    }

    fun getLastBiometricAuthTime(): Long = prefs.getLong(KEY_LAST_BIOMETRIC_AUTH_TIME, 0L)

    fun setLastBiometricAuthTime(time: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_BIOMETRIC_AUTH_TIME, time).apply()
    }

    // --- Theme & UI Appearance Preferences ---
    fun isDarkThemeEnabled(): Boolean = prefs.getBoolean(KEY_DARK_THEME_ENABLED, false)

    fun setDarkThemeEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_DARK_THEME_ENABLED, enabled)
            .putString(KEY_THEME_MODE, if (enabled) "DARK" else "LIGHT")
            .apply()
    }

    fun getUiAppearanceSettings(): com.example.ui.theme.UiAppearanceSettings {
        val storedMode = prefs.getString(KEY_THEME_MODE, null)
        val themeMode = if (storedMode != null) {
            com.example.ui.theme.ThemeMode.fromStored(storedMode)
        } else {
            if (isDarkThemeEnabled()) com.example.ui.theme.ThemeMode.DARK else com.example.ui.theme.ThemeMode.LIGHT
        }
        val storedBgPath = prefs.getString(KEY_BACKGROUND_IMAGE_PATH, null)?.takeIf { it.isNotBlank() }
        val validBgPath = storedBgPath?.takeIf { java.io.File(it).exists() }
        val blurDp = prefs.getFloat(
            KEY_BACKGROUND_BLUR_DP,
            com.example.ui.theme.UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP
        ).coerceIn(
            com.example.ui.theme.UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP,
            com.example.ui.theme.UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP
        )
        return com.example.ui.theme.UiAppearanceSettings(
            themeMode = themeMode,
            accentPalette = com.example.ui.theme.AccentPalette.fromStored(prefs.getString(KEY_ACCENT_PALETTE, null)),
            glassIntensity = com.example.ui.theme.GlassIntensity.fromStored(prefs.getString(KEY_GLASS_INTENSITY, null)),
            textScale = com.example.ui.theme.TextScalePreset.fromStored(prefs.getString(KEY_TEXT_SCALE_PRESET, null)),
            animationsEnabled = prefs.getBoolean(KEY_ANIMATIONS_ENABLED, true),
            backgroundImagePath = validBgPath,
            backgroundBlurDp = if (validBgPath != null) blurDp else com.example.ui.theme.UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP
        )
    }

    fun saveUiAppearanceSettings(settings: com.example.ui.theme.UiAppearanceSettings) {
        val clampedBlur = settings.backgroundBlurDp.coerceIn(
            com.example.ui.theme.UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP,
            com.example.ui.theme.UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP
        )
        val editor = prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_DARK_THEME_ENABLED, settings.themeMode == com.example.ui.theme.ThemeMode.DARK)
            .putString(KEY_ACCENT_PALETTE, settings.accentPalette.name)
            .putString(KEY_GLASS_INTENSITY, settings.glassIntensity.name)
            .putString(KEY_TEXT_SCALE_PRESET, settings.textScale.name)
            .putBoolean(KEY_ANIMATIONS_ENABLED, settings.animationsEnabled)
            .putFloat(KEY_BACKGROUND_BLUR_DP, clampedBlur)
        val bgPath = settings.backgroundImagePath?.takeIf { it.isNotBlank() }
        if (bgPath != null) {
            editor.putString(KEY_BACKGROUND_IMAGE_PATH, bgPath)
        } else {
            editor.remove(KEY_BACKGROUND_IMAGE_PATH)
        }
        editor.apply()
    }

    // --- Technician Live GPS Map Broadcasting ---
    fun isTechLiveGpsSharingEnabled(): Boolean = prefs.getBoolean(KEY_TECH_LIVE_GPS_SHARING, true)

    fun setTechLiveGpsSharingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TECH_LIVE_GPS_SHARING, enabled).apply()
    }

    fun isTechMissionOnlyGpsEnabled(): Boolean = prefs.getBoolean(KEY_TECH_MISSION_ONLY_GPS, true)

    fun setTechMissionOnlyGpsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TECH_MISSION_ONLY_GPS, enabled).apply()
    }

    fun getPreferredMapLayer(): String = prefs.getString(KEY_PREFERRED_MAP_LAYER, "STANDARD") ?: "STANDARD"

    fun setPreferredMapLayer(layerName: String) {
        prefs.edit().putString(KEY_PREFERRED_MAP_LAYER, layerName).apply()
    }

    // --- Initial Building Registration Onboarding ---
    fun isBuildingSetupCompleted(): Boolean = prefs.getBoolean(KEY_BUILDING_SETUP_COMPLETED, false)

    fun setBuildingSetupCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_BUILDING_SETUP_COMPLETED, completed).apply()
    }

    // --- Cross-Device Join Request State & Applicant Mapping ---
    fun saveJoinRequestApplicantUid(unitId: String, applicantUid: String) {
        if (unitId.isBlank() || applicantUid.isBlank()) return
        prefs.edit().putString(PREFIX_JOIN_APPLICANT_UID + unitId, applicantUid).apply()
    }

    fun getJoinRequestApplicantUid(unitId: String): String {
        if (unitId.isBlank()) return ""
        return prefs.getString(PREFIX_JOIN_APPLICANT_UID + unitId, "") ?: ""
    }

    fun savePendingCloudJoinRequest(
        buildingId: String,
        inviteToken: String,
        residentName: String,
        residentPhone: String,
        unitNumber: Int,
        unitId: String,
        requestedRole: String = "RESIDENT"
    ) {
        prefs.edit()
            .putString(KEY_PENDING_JOIN_BLD_ID, buildingId)
            .putString(KEY_PENDING_JOIN_TOKEN, inviteToken)
            .putString(KEY_PENDING_JOIN_NAME, residentName)
            .putString(KEY_PENDING_JOIN_PHONE, residentPhone)
            .putInt(KEY_PENDING_JOIN_UNIT_NO, unitNumber)
            .putString(KEY_PENDING_JOIN_UNIT_ID, unitId)
            .putString(KEY_PENDING_JOIN_ROLE, requestedRole)
            .apply()
    }

    fun getPendingCloudJoinRequest(): PendingCloudJoinDraft? {
        val bldId = prefs.getString(KEY_PENDING_JOIN_BLD_ID, "") ?: ""
        val token = prefs.getString(KEY_PENDING_JOIN_TOKEN, "") ?: ""
        if (bldId.isBlank() || token.isBlank()) return null
        return PendingCloudJoinDraft(
            buildingId = bldId,
            inviteToken = token,
            residentName = prefs.getString(KEY_PENDING_JOIN_NAME, "") ?: "",
            residentPhone = prefs.getString(KEY_PENDING_JOIN_PHONE, "") ?: "",
            unitNumber = prefs.getInt(KEY_PENDING_JOIN_UNIT_NO, 1),
            unitId = prefs.getString(KEY_PENDING_JOIN_UNIT_ID, "") ?: "",
            requestedRole = prefs.getString(KEY_PENDING_JOIN_ROLE, "RESIDENT") ?: "RESIDENT"
        )
    }

    fun clearPendingCloudJoinRequest() {
        prefs.edit()
            .remove(KEY_PENDING_JOIN_BLD_ID)
            .remove(KEY_PENDING_JOIN_TOKEN)
            .remove(KEY_PENDING_JOIN_NAME)
            .remove(KEY_PENDING_JOIN_PHONE)
            .remove(KEY_PENDING_JOIN_UNIT_NO)
            .remove(KEY_PENDING_JOIN_UNIT_ID)
            .remove(KEY_PENDING_JOIN_ROLE)
            .apply()
    }

    fun getNotifiedPendingUnitKeys(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_PENDING_UNIT_KEYS, emptySet())?.toSet() ?: emptySet()

    fun markPendingUnitNotified(key: String) {
        if (key.isBlank()) return
        val updated = getNotifiedPendingUnitKeys().toMutableSet().apply { add(key) }
        prefs.edit().putStringSet(KEY_NOTIFIED_PENDING_UNIT_KEYS, updated).apply()
    }

    fun removeNotifiedPendingUnitKeysForUnit(unitId: String) {
        if (unitId.isBlank()) return
        val filtered = getNotifiedPendingUnitKeys().filterNot { it.startsWith("$unitId|") }.toSet()
        prefs.edit().putStringSet(KEY_NOTIFIED_PENDING_UNIT_KEYS, filtered).apply()
    }

    fun getNotifiedAnnouncementKeys(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_ANNOUNCEMENT_KEYS, emptySet())?.toSet() ?: emptySet()

    fun markAnnouncementNotified(key: String) {
        if (key.isBlank()) return
        val updated = getNotifiedAnnouncementKeys().toMutableSet().apply { add(key) }
        prefs.edit().putStringSet(KEY_NOTIFIED_ANNOUNCEMENT_KEYS, updated).apply()
    }

    fun getNotifiedPollIds(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_POLL_IDS, emptySet())?.toSet() ?: emptySet()

    fun markPollNotified(pollId: String) {
        if (pollId.isBlank()) return
        val updated = getNotifiedPollIds().toMutableSet().apply { add(pollId) }
        prefs.edit().putStringSet(KEY_NOTIFIED_POLL_IDS, updated).apply()
    }

    fun getNotifiedDirectMessageIds(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_DIRECT_MESSAGE_IDS, emptySet())?.toSet() ?: emptySet()

    fun markDirectMessageNotified(messageId: String) {
        if (messageId.isBlank()) return
        val updated = getNotifiedDirectMessageIds().toMutableSet().apply { add(messageId) }
        prefs.edit().putStringSet(KEY_NOTIFIED_DIRECT_MESSAGE_IDS, updated).apply()
    }

    fun getNotifiedDueReminderKeys(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_DUE_REMINDER_MONTH_KEYS, emptySet())?.toSet() ?: emptySet()

    fun markDueReminderNotified(monthUnitKey: String) {
        if (monthUnitKey.isBlank()) return
        val updated = getNotifiedDueReminderKeys().toMutableSet().apply { add(monthUnitKey) }
        prefs.edit().putStringSet(KEY_NOTIFIED_DUE_REMINDER_MONTH_KEYS, updated).apply()
    }

    fun saveActiveBuildingId(buildingId: String) {
        if (buildingId.isBlank()) return
        prefs.edit().putString(KEY_ACTIVE_BUILDING_ID, buildingId.trim()).apply()
    }

    fun getActiveBuildingId(): String =
        prefs.getString(KEY_ACTIVE_BUILDING_ID, "") ?: ""

    fun resetForEmptyDatabase() {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .remove(KEY_AUTH_MODE)
            .remove(KEY_LOGGED_IN_ROLE)
            .putBoolean(KEY_BUILDING_SETUP_COMPLETED, false)
            .remove(KEY_LOGGED_IN_UNIT_ID)
            .remove(KEY_LOGGED_IN_TECHNICIAN_ID)
            .remove(KEY_NOTIFIED_PENDING_UNIT_KEYS)
            .remove(KEY_NOTIFIED_ANNOUNCEMENT_KEYS)
            .remove(KEY_NOTIFIED_POLL_IDS)
            .remove(KEY_NOTIFIED_DIRECT_MESSAGE_IDS)
            .remove(KEY_NOTIFIED_DUE_REMINDER_MONTH_KEYS)
            .apply()
    }
}

data class PendingCloudJoinDraft(
    val buildingId: String,
    val inviteToken: String,
    val residentName: String,
    val residentPhone: String,
    val unitNumber: Int,
    val unitId: String,
    val requestedRole: String
)
