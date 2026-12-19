# MarketPulse — Project Audit & Complete Setup Guide

## 1. Project Structure Audit: Is Everything Proper?
Based on the zip metadata provided (`MarketPulse (2).zip`), **yes, the project structure is complete and well-organized.** It is a standard **native Android application** built with **Kotlin**, **Jetpack Compose** (UI), **Room Database** (local storage), and a **Foreground Service** (background monitoring).

### Key Components Verified:
*   **Build & Gradle Files:** `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, and `gradle-wrapper.properties` are all present.
*   **App Module & Manifest:** `app/build.gradle.kts`, `AndroidManifest.xml`, and `proguard-rules.pro` are included.
*   **UI Layer (`ui/`):** Uses Jetpack Compose (`DashboardScreen.kt`, `FeedsScreen.kt`, `SettingsScreen.kt`, `BackupScreen.kt`, `Theme.kt`, `MainViewModel.kt`).
*   **Data Layer (`data/`):** Local SQLite database via Room (`AppDatabase.kt`, `Daos.kt`, `Entities.kt`) and preferences (`ConfigStore.kt`).
*   **Networking (`net/`):** HTTP client, BSE scraper/parser, RSS feed parser, LLM client, and Telegram Bot client.
*   **Engine & Background Service (`engine/`, `service/`):** News deduplication and processing pipeline, command handler, boot receiver, alarm scheduler, and foreground service.
*   **Backup (`backup/`):** `BackupManager.kt` for exporting/importing app data.
*   **Unit Tests (`src/test/`):** Includes `BseParserTest.kt` and `DedupTest.kt`.

---

## 2. What Does MarketPulse Do?
MarketPulse is an automated, on-device **financial news and market announcement monitor** designed to run persistently on an Android phone. 

Based on the source files, its core workflow is:
1.  **Fetches Market Data:** Periodically scans **BSE (Bombay Stock Exchange)** announcements (`BseParser.kt`) and custom **RSS feeds** (`RssParser.kt`) via `ScanAlarm.kt` and `MarketMonitorForegroundService.kt`.
2.  **Deduplicates & Processes:** Uses `NewsPipeline.kt` and `AppDatabase.kt` to filter out duplicate news items it has already seen.
3.  **AI Summarization / Analysis:** Sends new items to an LLM API (`LlmClient.kt`) to summarize, categorize, or analyze their market impact.
4.  **Telegram Alerts & Bot Control:** Sends processed alerts to you via **Telegram** (`TelegramClient.kt`) and likely lets you send commands back to the app via Telegram (`CommandHandler.kt`).
5.  **Persistence & Backup:** Automatically restarts after a phone reboot (`BootCompletedReceiver.kt`) and supports backing up/restoring your configuration and feeds (`BackupManager.kt`).

---

## 3. Required External Connections & Credentials
You **will** need external accounts/API keys for the full functionality to work:

1.  **Internet Access:** Required on the Android device/emulator to fetch BSE/RSS feeds and call APIs.
2.  **Telegram Bot Token & Chat ID:**
    *   Needed by `TelegramClient.kt` to send alerts to your phone/channel.
    *   *How to get it:* Open Telegram, message **@BotFather**, send `/newbot`, and copy the **Bot Token**. Message your new bot, then get your **Chat ID** (e.g., via `@userinfobot` or the Telegram `getUpdates` API URL).
3.  **LLM API Key (AI Provider):**
    *   Needed by `LlmClient.kt` (typically OpenAI, Anthropic Claude, Gemini, or OpenRouter—check `SettingsScreen.kt` or `LlmClient.kt` in Android Studio for the exact provider/base URL).
    *   *How to get it:* Create an account on the relevant AI provider's developer console and generate an API key.
4.  **RSS Feed URLs:**
    *   Configured inside the app's **Feeds** screen (`FeedsScreen.kt`).

*(Note: Once the app is running, check the in-app **Settings** screen to enter these keys—no hardcoded secrets should be required in the code.)*

---

## 4. How to Set Up and Run This Project

### Prerequisites
*   **Android Studio** (Latest stable version, e.g., Ladybug / Meerkat or newer).
*   **JDK 17** (Android Studio usually bundles this automatically).
*   **An Android Phone** (Android 8.0+ / API 26+) with **Developer Options & USB Debugging** enabled, **OR** an Android Emulator created in Android Studio.

### Step-by-Step Setup
1.  **Extract the Zip:**
    *   Unzip `MarketPulse (2).zip` to a simple folder path with no special characters (e.g., `C:\Projects\MarketPulse` or `~/Projects/MarketPulse`).
2.  **Open in Android Studio:**
    *   Launch Android Studio → click **Open** → select the inner `MarketPulse` folder (the one containing `build.gradle.kts` and `settings.gradle.kts`).
3.  **Sync Gradle:**
    *   Wait for Android Studio to download dependencies and complete **Gradle Sync**. Check the **Build** tab at the bottom for any errors.
    *   *(Optional)* Verify the existing `MarketPulse/README.md` inside the project for any project-specific notes Claude already wrote.
4.  **Run Unit Tests (Optional Sanity Check):**
    *   Open the Terminal inside Android Studio and run:
        *   **Windows:** `.\gradlew.bat test`
        *   **macOS/Linux:** `./gradlew test`
5.  **Build & Install on Your Device:**
    *   Connect your Android phone via USB (or start an Emulator).
    *   Select your device in the top toolbar dropdown and click the green **Run (Play)** button.
    *   Alternatively, build an APK via **Build → Build Bundle(s) / APK(s) → Build APK(s)** and sideload the generated `.apk` onto your phone.

### Important Post-Install Configuration (On the Phone)
Because this app runs a **Foreground Service** and **Alarms** to monitor news continuously:
1.  **Allow Notifications:** Grant notification permission when prompted (required on Android 13+).
2.  **Disable Battery Optimization:** Go to Android **Settings → Apps → MarketPulse → Battery → Unrestricted** so the OS doesn't kill the background scanner.
3.  **Configure Connections:** Open the **Settings** tab inside MarketPulse to paste your **Telegram Bot Token**, **Chat ID**, and **LLM API Key**.
4.  **Add Feeds & Start:** Add your RSS feeds in the **Feeds** tab, then start the monitor from the **Dashboard**.

---
