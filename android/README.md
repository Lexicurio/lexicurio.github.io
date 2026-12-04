# Lexicurio for Android

The same game as the iPhone app, written in Kotlin with Jetpack Compose. Each day everyone gets the same seven common words (the same seven as on iPhone, because the word list and the seeded daily pick are ported bit for bit) and types one synonym for each. Rarer synonyms score more, 10 to 100 per word.

| iPhone | Android |
|---|---|
| SwiftUI | Jetpack Compose (Material 3) |
| Game Center leaderboards and achievements | Google Play Games Services |
| StoreKit 2, `com.lexicurio.app.pro` | Google Play Billing 8, same product ID |
| AdMob + UMP + App Tracking Transparency | AdMob + UMP (Android has no tracking prompt) |

## Project layout

| Path | What it is |
|---|---|
| `app/src/main/assets/words.json` | The iPhone app's word list, unchanged. |
| `app/src/main/java/com/lexicurio/app/game` | Word bank, scoring, the seeded daily puzzle and the game state. |
| `.../ui` | Compose screens: Play, Leaderboard, Medals, Settings. |
| `.../games` | Play Games sign-in, leaderboards and medal awarding. |
| `.../store` | Play Billing purchase of Lexicurio Pro. |
| `.../ads` | Consent (UMP), banner, interstitial, rewarded and app open ads. |
| `app/src/main/res/values/games-ids.xml` | Play Games IDs (placeholders until Play Console is set up). |
| `app/src/test` | Unit tests for the game rules, including "same daily words as iPhone". |
| `store/icon-512.png` | The 512 x 512 icon Play Console asks for. |

GitHub Actions (`.github/workflows/android.yml`) runs the tests and builds a debug APK on every push that touches `android/`. The APK is attached to each run as `lexicurio-debug-apk`.

## Build and run

1. Install [Android Studio](https://developer.android.com/studio).
2. File > Open, and pick this `android` folder. Let Gradle sync.
3. Run on an emulator (Device Manager > create a Pixel device) or on a phone with USB debugging on.

Debug builds always use Google's **test** ads.

## How leaderboards and medals work on Android

Play Games daily leaderboards reset at midnight Pacific time and keep no history, while Lexicurio's day runs on UTC and medals need yesterday's final standings. So the daily scores use two all-time leaderboards that take turns: **Daily Seven A** on even puzzle numbers and **Daily Seven B** on odd ones. Each value sent is `puzzleNumber × 1000 + score` (for example 11512 for 512 points on puzzle No. 11). The app decodes these, so players see plain scores in the app. In the Play Games app itself these two boards show the encoded numbers, so the app only links out to **Best Ever**, an ordinary leaderboard.

When the app opens, it reads the top of yesterday's board. If the player finished in the top three, they get a medal in their cabinet and the matching achievement unlocks.

iPhone and Android players are on separate leaderboards. A shared leaderboard would need a small server.

## Setup in Google's consoles

### Play Console (one-time $25 account)

1. Create the app **Lexicurio**, default language English, App, Free.
2. **Play Games Services** (Grow users > Play Games Services > Setup and management > Configuration): create a new game project for Lexicurio, then add credentials for Android with package `com.lexicurio.app` and the SHA-1 of the app signing key (Play Console > Test and release > App integrity), and a second credential with the upload key's SHA-1 for local testing.
3. Create the leaderboards and achievements:

   | Kind | Name | Settings |
   |---|---|---|
   | Leaderboard | Daily Seven A | Numeric, no decimals, higher is better, limits 1000 to 99,999,999 |
   | Leaderboard | Daily Seven B | Same as A |
   | Leaderboard | Best Ever | Numeric, higher is better, limits 0 to 700 |
   | Achievement | Gold Medal | Standard, 100 points |
   | Achievement | Silver Medal | Standard, 50 points |
   | Achievement | Bronze Medal | Standard, 25 points |

   Use the medal images in the project's `lexicurio/medals` folder (512 x 512 icons are needed).
4. Configuration > **Get resources**, Android (XML). Copy each ID into `app/src/main/res/values/games-ids.xml` (the project ID goes in `game_services_project_id`).
5. Publish the Play Games configuration (Play Games Services > Publish).
6. **In-app product**: Monetize with Play > Products > One-time products > Create, product ID `com.lexicurio.app.pro`, name "Lexicurio Pro", price $2.99. The app's first build must be uploaded before products can be created.

### AdMob

1. Apps > Add app > Android, "not listed yet", name Lexicurio.
2. Create four ad units: Banner, Interstitial, Rewarded ("Rewarded Hint"), App open.
3. Put the app ID in `app/build.gradle.kts` (`admobAppId`, the release value) and the four unit IDs in `ads/AdUnits.kt` (`RELEASE_...`).
4. The Europe and US-state consent messages already published in Privacy & messaging apply to all apps in the account; check that Lexicurio (Android) is ticked.
5. After launch, link the Play Store listing to the AdMob app.

### Sign a release

1. In Android Studio: Build > Generate Signed App Bundle > Android App Bundle > Create new key store. Keep the `.jks` file and its passwords somewhere safe, outside the repository. Losing it means asking Google to reset the upload key.
2. Optional, for command line builds: create `android/keystore.properties` (never committed) with
   ```
   storeFile=/path/to/upload.jks
   storePassword=...
   keyAlias=upload
   keyPassword=...
   ```
   then run `./gradlew bundleRelease`. The bundle is `app/build/outputs/bundle/release/app-release.aab`.
3. Raise `versionCode` in `app/build.gradle.kts` for every upload.

### Testing and launch

New personal Play developer accounts must run a **closed test with at least 12 testers for 14 days in a row** before they can apply for production access. Upload the bundle to a closed testing track, add the testers' Google accounts, and share the opt-in link.

For the store listing, Play needs: the 512 x 512 icon (`store/icon-512.png`), a 1024 x 500 feature graphic, at least 2 phone screenshots, the privacy policy URL (https://lexicurio.github.io/privacy.html), the Data safety form (AdMob collects device or other IDs, approximate location, app interactions and diagnostics, for advertising and analytics; Play Billing handles purchase history), the content rating questionnaire, and the "Contains ads" declaration.
