package com.lexicurio.app.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lexicurio.app.ads.AdsManager
import com.lexicurio.app.store.BillingManager

/** The GitHub Pages site in /docs. */
object AppLinks {
    const val SITE = "https://lexicurio.github.io"
    const val PRIVACY = "$SITE/privacy.html"
    const val SUPPORT = "$SITE/support.html"
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val activity = LocalContext.current as Activity
    val uri = LocalUriHandler.current
    val store = BillingManager

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Settings")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Ad-free")
            Card {
                if (store.isAdFree) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Verified, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Lexicurio Pro is active. No ads, free hints.", color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Lexicurio Pro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Footnote("A one-time purchase that removes every ad and makes practice hints free.")
                    }
                    Button(onClick = { store.buy(activity) }, enabled = store.pro != null && !store.purchaseInFlight) {
                        Text(store.priceLabel)
                    }
                }
                TextButton(onClick = store::restore) { Text("Restore purchases") }
                store.message?.let { Footnote(it) }
            }

            if (AdsManager.privacyOptionsRequired) {
                SectionTitle("Privacy")
                Card {
                    TextButton(onClick = { AdsManager.showPrivacyOptions(activity) }) { Text("Ad privacy choices") }
                }
            }

            SectionTitle("About")
            Card {
                TextButton(onClick = { uri.openUri(AppLinks.PRIVACY) }) { Text("Privacy policy") }
                TextButton(onClick = { uri.openUri(AppLinks.SUPPORT) }) { Text("Support") }
                Footnote("Synonyms from WordNet (Princeton University) and the Moby Thesaurus (public domain). Word frequencies from wordfreq.")
            }
        }
    }
}
