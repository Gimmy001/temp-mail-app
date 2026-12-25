package com.tempmail.app

import com.tempmail.app.data.local.AccountStorage
import com.tempmail.app.model.TempAccount

class FakeAccountStorage(
    private var account: TempAccount? = null,
    private var darkMode: Boolean? = null,
) : AccountStorage {
    override fun getAccount(): TempAccount? = account
    override fun saveAccount(account: TempAccount) {
        this.account = account
    }
    override fun clearAccount() {
        this.account = null
    }
    override fun isDarkModeOverride(): Boolean? = darkMode
    override fun setDarkModeOverride(enabled: Boolean?) {
        this.darkMode = enabled
    }
}
