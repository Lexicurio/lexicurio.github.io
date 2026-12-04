package com.lexicurio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.lexicurio.app.ads.AdsManager
import com.lexicurio.app.ads.BannerAd

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Play", Icons.AutoMirrored.Filled.MenuBook),
    Tab("Leaderboard", Icons.Filled.FormatListNumbered),
    Tab("Medals", Icons.Filled.MilitaryTech),
    Tab("Settings", Icons.Filled.Settings),
)

@Composable
fun RootScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Column(Modifier.background(NavigationBarDefaults.containerColor).navigationBarsPadding()) {
                NavigationBar(windowInsets = WindowInsets(0)) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
                if (AdsManager.canShowAds) BannerAd()
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        when (tab) {
            0 -> PlayScreen(modifier)
            1 -> LeaderboardScreen(modifier)
            2 -> MedalsScreen(modifier)
            else -> SettingsScreen(modifier)
        }
    }
}
