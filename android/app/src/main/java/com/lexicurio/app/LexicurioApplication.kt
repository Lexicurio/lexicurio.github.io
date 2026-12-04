package com.lexicurio.app

import android.app.Application
import com.lexicurio.app.ads.AdsManager
import com.lexicurio.app.game.WordBank
import com.lexicurio.app.games.PlayGamesManager
import com.lexicurio.app.store.BillingManager

class LexicurioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WordBank.load(this)
        PlayGamesManager.initialize(this)
        BillingManager.start(this)
        AdsManager.setAdFree(BillingManager.isAdFree, this)
    }
}
