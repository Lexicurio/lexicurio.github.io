package com.lexicurio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.lexicurio.app.ads.AdsManager
import com.lexicurio.app.games.PlayGamesManager
import com.lexicurio.app.store.BillingManager
import com.lexicurio.app.ui.LexicurioTheme
import com.lexicurio.app.ui.RootScreen

class MainActivity : ComponentActivity() {
    private var firstStart = true

    /** Shows an app open ad when the whole app comes back to the foreground. */
    private val appForeground = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            if (firstStart) { firstStart = false; return }
            AdsManager.showAppOpenIfAvailable(this@MainActivity)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PlayGamesManager.attach(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(appForeground)

        setContent {
            LexicurioTheme {
                RootScreen()
            }
            LaunchedEffect(Unit) {
                AdsManager.startIfAllowed(this@MainActivity)
                PlayGamesManager.refreshSignIn()
            }
            LaunchedEffect(Unit) {
                snapshotFlow { BillingManager.isAdFree }.collect { AdsManager.setAdFree(it, applicationContext) }
            }
        }
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appForeground)
        super.onDestroy()
    }
}
