# Metro Rush — Release & Implementation Reference (v1.1.2)

## 1. Release Overview
- **App Name:** Metro Rush
- **Application ID:** `com.metrorush.transit.subwaypuzzle`
- **Version Name:** `1.1.2`
- **Version Code:** `4`
- **Target SDK:** API 36 (Android 14/15)
- **Min SDK:** API 26 (Android 8.0)
- **Primary Release Artifact:** `app/release/app-release.aab`

---

## 2. Google Play Console Configuration

### A. Excluded Countries / Distribution
Per content rating / local regulation compliance, distribution is restricted in:
- **Taiwan (`TW`)**
- **Indonesia (`ID`)**

*(To configure: **Release** → **Production** → **Countries / regions** → Remove Taiwan and Indonesia).*

### B. Advertising ID Declaration
- **Declaration Required:** Yes (targeting Android 13+ with AdMob SDK).
- **Declaration Path:** **App content** → **Advertising ID** → Select **Yes**.
- **Usage Purpose:** Select **Advertising or marketing**.

### C. Store Listing What's New / Release Notes
```text
Welcome to the Dispatcher Update! 🚇✨

• Dispatcher Assistance: Stuck on a tricky route? You can now watch the dispatcher solve the tracks step-by-step or instantly clear the line using your Metro Coins!
• New Train Engine: Unlock the high-speed "Crimson Bullet" for extra starting moves and bonus time on Rush Hour lines.
• Smarter Station Upgrades: Upgraded the Concourse Clock to give you extra seconds on countdown levels.
• Live Leaderboards: Google Play Games leaderboards are now active—compete with friends for Top Transit Director and Route Mastery Stars!
• Gameplay Polish: Smoother track rotations, clearer route status indicators, and general performance improvements.

Thank you for playing Metro Rush! Keep the trains moving on time! 🚆💨
```

---

## 3. Implemented Features & Technical Summary

### A. Dispatcher Assistance (Game Over Recovery)
- **File:** `app/src/main/java/com/metrorush/game/viewmodel/GameViewModel.kt`, `GameplayScreen.kt`
- **Feature:**
  - When moves run out or timer expires, players can use their in-game **Metro Coins** instead of restarting.
  - **Watch Solution (`250` Metro Coins):** Runs an animated auto-solve coroutine (`solveLevelWithAnimation`), clicking and rotating tiles with sound effects step-by-step to show the winning route.
  - **Instant Complete (`500` Metro Coins):** Instantly aligns all tiles to target rotations and completes the level.

### B. Fleet Expansion & Train Perks
- **File:** `app/src/main/java/com/metrorush/game/model/GamePreferences.kt`
- **New Train:** Added **Crimson Bullet** (Cost: 8 Transit Tokens, +5 bonus starting moves, +15s bonus time on countdown levels).
- **Perk Rebalancing:**
  - **Cobalt Express:** Baseline fleet engine.
  - **Orange Sprinter:** +2 bonus starting moves on all district lines.
  - **Emerald Eco-Tram:** +3 bonus starting moves & +20% Metro Coins.
  - **Golden Metro Master:** +4 bonus starting moves & +40% Metro Coins.
  - **Crimson Bullet:** +5 bonus starting moves & +15s on Rush timers.
- **Concourse Clock Station Upgrade:** Now gives +5 seconds countdown time per upgrade level.
- **HUD Indicator:** Added a visual bonus badge pill in the gameplay top bar showing active train + station bonus moves.

### C. Monetization & Google AdMob
- **Files:** `AdManager.kt`, `app/build.gradle.kts`, `AndroidManifest.xml`, `strings.xml`
- **Dependency:** `com.google.android.gms:play-services-ads:23.0.0`
- **Implementation:** Google AdMob is fully active in production. Interstitial ads load and display every 5 completed levels (`AD_FREQUENCY = 5`) with pacing frequency controls (`AdManager.onLevelCleared`).

### D. Google Play Games Services Leaderboards
- **Files:** `PlayGamesManager.kt`, `strings.xml`
- **Project ID:** Configured in `strings.xml` (`229237807803`).
- **Leaderboards:**
  - Top Transit Directors (`CgkIu7WN_dUGEAIQAQ`)
  - Route Mastery Stars (`CgkIu7WN_dUGEAIQAg`)
- **Automatic Sync:** Scores automatically synchronize upon level victory (`PlayGamesManager.syncScores`).
- **Activity Context Safety:** Added `Context.findActivity()` resolution and graceful sign-in fallback handling.
