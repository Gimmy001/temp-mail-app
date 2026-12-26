package com.tempmail.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.TempAccount

interface AccountStorage {
    fun getAccount(): TempAccount?
    fun saveAccount(account: TempAccount)
    fun clearAccount()
    fun isDarkModeOverride(): Boolean?
    fun setDarkModeOverride(enabled: Boolean?)
    fun getSessionExpiryMillis(): Long = 0L
    fun setSessionExpiryMillis(expiryMillis: Long) {}
    fun getSessionDurationMinutes(): Int = 10
    fun setSessionDurationMinutes(minutes: Int) {}
    fun isPremiumPreview(): Boolean = false
    fun setPremiumPreview(enabled: Boolean) {}
    fun isHapticsEnabled(): Boolean = true
    fun setHapticsEnabled(enabled: Boolean) {}
    fun getDeletedMessageIds(): Set<String> = emptySet()
    fun addDeletedMessageId(messageId: String) {}
    fun clearDeletedMessageIds() {}
    fun isNotificationsEnabled(): Boolean = true
    fun setNotificationsEnabled(enabled: Boolean) {}
    fun getActiveTag(): String = ""
    fun setActiveTag(tag: String) {}
    fun getAddressHistoryJson(): String = "[]"
    fun setAddressHistoryJson(json: String) {}
}

class SharedPrefsAccountStorage(context: Context) : AccountStorage {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    override fun getAccount(): TempAccount? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val address = prefs.getString(KEY_ADDRESS, null) ?: return null
        val password = prefs.getString(KEY_PASSWORD, null) ?: return null
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val createdAt = prefs.getString(KEY_CREATED_AT, "") ?: ""
        val provider = MailProvider.fromId(prefs.getString(KEY_PROVIDER, null))
        return TempAccount(
            id = id,
            address = address,
            password = password,
            token = token,
            createdAt = createdAt,
            provider = provider,
        )
    }

    override fun saveAccount(account: TempAccount) {
        prefs.edit()
            .putString(KEY_ID, account.id)
            .putString(KEY_ADDRESS, account.address)
            .putString(KEY_PASSWORD, account.password)
            .putString(KEY_TOKEN, account.token)
            .putString(KEY_CREATED_AT, account.createdAt)
            .putString(KEY_PROVIDER, account.provider.id)
            .apply()
    }

    override fun clearAccount() {
        prefs.edit()
            .remove(KEY_ID)
            .remove(KEY_ADDRESS)
            .remove(KEY_PASSWORD)
            .remove(KEY_TOKEN)
            .remove(KEY_CREATED_AT)
            .remove(KEY_PROVIDER)
            .remove(KEY_SESSION_EXPIRY)
            .apply()
    }

    override fun isDarkModeOverride(): Boolean? {
        return if (prefs.contains(KEY_DARK_MODE)) {
            prefs.getBoolean(KEY_DARK_MODE, false)
        } else {
            null
        }
    }

    override fun setDarkModeOverride(enabled: Boolean?) {
        prefs.edit().apply {
            if (enabled == null) remove(KEY_DARK_MODE) else putBoolean(KEY_DARK_MODE, enabled)
        }.apply()
    }

    override fun getSessionExpiryMillis(): Long = prefs.getLong(KEY_SESSION_EXPIRY, 0L)

    override fun setSessionExpiryMillis(expiryMillis: Long) {
        prefs.edit().putLong(KEY_SESSION_EXPIRY, expiryMillis).apply()
    }

    override fun getSessionDurationMinutes(): Int =
        prefs.getInt(KEY_SESSION_DURATION, 10).let { if (it >= 30) 30 else 10 }

    override fun setSessionDurationMinutes(minutes: Int) {
        val safe = if (minutes >= 30) 30 else 10
        prefs.edit().putInt(KEY_SESSION_DURATION, safe).apply()
    }

    override fun isPremiumPreview(): Boolean = prefs.getBoolean(KEY_PREMIUM_PREVIEW, false)

    override fun setPremiumPreview(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREMIUM_PREVIEW, enabled).apply()
    }

    override fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)

    override fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    }

    override fun getDeletedMessageIds(): Set<String> {
        return prefs.getStringSet(KEY_DELETED_IDS, emptySet())?.toSet() ?: emptySet()
    }

    override fun addDeletedMessageId(messageId: String) {
        val updated = (prefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(messageId)
        prefs.edit().putStringSet(KEY_DELETED_IDS, updated).apply()
    }

    override fun clearDeletedMessageIds() {
        prefs.edit().remove(KEY_DELETED_IDS).apply()
    }

    override fun isNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    override fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    override fun getActiveTag(): String = prefs.getString(KEY_ACTIVE_TAG, "") ?: ""

    override fun setActiveTag(tag: String) {
        prefs.edit().putString(KEY_ACTIVE_TAG, tag.trim()).apply()
    }

    override fun getAddressHistoryJson(): String = prefs.getString(KEY_ADDRESS_HISTORY, "[]") ?: "[]"

    override fun setAddressHistoryJson(json: String) {
        prefs.edit().putString(KEY_ADDRESS_HISTORY, json).apply()
    }

    private companion object {
        const val PREFS_NAME = "tempmail_prefs"
        const val KEY_ID = "account_id"
        const val KEY_ADDRESS = "account_address"
        const val KEY_PASSWORD = "account_password"
        const val KEY_TOKEN = "account_token"
        const val KEY_CREATED_AT = "account_created_at"
        const val KEY_PROVIDER = "account_provider"
        const val KEY_DARK_MODE = "dark_mode_override"
        const val KEY_SESSION_EXPIRY = "session_expiry_millis"
        const val KEY_SESSION_DURATION = "session_duration_minutes"
        const val KEY_PREMIUM_PREVIEW = "premium_preview"
        const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        const val KEY_DELETED_IDS = "deleted_message_ids"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_ACTIVE_TAG = "active_address_tag"
        const val KEY_ADDRESS_HISTORY = "address_history_json"
    }
}
