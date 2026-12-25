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

    private companion object {
        const val PREFS_NAME = "tempmail_prefs"
        const val KEY_ID = "account_id"
        const val KEY_ADDRESS = "account_address"
        const val KEY_PASSWORD = "account_password"
        const val KEY_TOKEN = "account_token"
        const val KEY_CREATED_AT = "account_created_at"
        const val KEY_PROVIDER = "account_provider"
        const val KEY_DARK_MODE = "dark_mode_override"
    }
}
