# 1. Build a fresh APK
.\gradlew.bat :app:assembleDebug

# 2. Copy it to app-release.apk
Copy-Item "app\build\outputs\apk\debug\app-debug.apk" -Destination "app-release.apk" -Force

# 3. Overwrite the APK inside the existing v1.0.0 release
gh release upload v1.0.0 "app-release.apk" --repo Rushi200410/PulseTrack --clobber


Quick Shortcut for Small Fixes
If you don't want to change the tag number (v1.0.0) and just want to silently replace the existing APK inside v1.0.0, run:
`gh release upload v1.0.0 "build\app\outputs\flutter-apk\app-release.apk" --repo Rushi200410/Hisab-kitab --clobber`






# MarketPulse 24/7

Native Kotlin / Jetpack Compose Android app that polls financial RSS feeds (and BSE corporate
announcements), filters and summarizes news with Gemini or Groq, and sends alerts to a Telegram
group. It can be controlled remotely through Telegram admin commands.

## Build and run

- Android Studio (Ladybug 2024.2 or newer, JDK 17): `File > Open` this folder, let Gradle sync, press Run.
- Command line: set `ANDROID_HOME` (or `sdk.dir` in `local.properties`), then `./gradlew assembleDebug`
  and `./gradlew testDebugUnitTest`.
- Versions: Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Room 2.6.1, Compose BOM 2024.12.01.

## One-time setup in the app

1. **Telegram**: create a bot with `@BotFather` (copy the token), add the bot to your group,
   and get the group chat ID (looks like `-100xxxxxxxxxx`). Get your own numeric user ID from
   `@userinfobot`.
2. **AI key**: create a free key at Google AI Studio (Gemini) and/or Groq Console.
3. Open **Settings**, fill the fields, tap **Save settings**, then **Send test Telegram message**.
4. On the **Dashboard**, tap **Disable battery optimisation**, then turn the monitor **ON**
   (Android 13+ asks for the notification permission at this point).

## Admin commands (send from your own Telegram account)

`/status` `/pause` `/resume` `/scan` `/addfeed Name | https://url` `/keywords`
`/addkeyword word` `/blockkeyword word` `/help`

Commands from any other user are silently ignored. Commands older than 5 minutes are ignored.

## Project layout (`app/src/main/java/com/marketpulse`)

| Folder | Contents |
| :--- | :--- |
| `data/` | Room entities, DAOs, database, default feeds, encrypted `ConfigStore` (AppConfig) |
| `net/` | OkHttp client with browser User-Agent, RSS/Atom parser, `BseParser` (JSON), Gemini/Groq client, Telegram client |
| `engine/` | `NewsPipeline` (freshness, SHA-256 + Jaccard dedup, keyword rules, LLM, Telegram), `CommandHandler`, `MonitorState` |
| `service/` | `MarketMonitorForegroundService` (wake lock per cycle, notification actions), `BootCompletedReceiver` |
| `backup/` | `BackupManager` (ZIP with `config.json` + `history.json`, validated, transactional restore) |
| `ui/` | `MainViewModel` and the four screens |
| `res/` | strings, colors, Material 3 DayNight theme, notification icon, adaptive launcher icons |

## Notes

- **Never compiled yet.** The code was written without an Android SDK; expect to fix small compile
  or version issues on first sync.
- **Foreground service type is `specialUse`, not `dataSync`.** On Android 15 a `dataSync` service is
  force-stopped after about 6 hours a day and cannot be started from the boot receiver, which would
  break 24/7 operation. For Play Store distribution, `specialUse` needs a declared justification.
- **Battery optimisation must be turned off** (Dashboard banner). Scans are triggered by an AlarmManager
  alarm and Telegram commands by a 25-second long poll. Without the exemption, Android's Doze mode
  delays alarms (to about one per 9 minutes) and blocks the network while the screen is off, so the
  30-300 s interval and remote commands will not be reliable. Some phone makers (Xiaomi, Oppo, Vivo,
  Samsung) add their own background limits: also allow auto-start and "no restrictions" for the app.
- A single article the AI provider rejects is skipped and does not block later ones. A Telegram message
  with malformed markup is resent as plain text.
- **BSE announcements** use the `api.bseindia.com` JSON endpoint with a `Referer` header. That endpoint
  is unofficial and its field names and access rules were not verified against the live service.
  If it fails, the Dashboard log shows `ERROR BSE ...`; disable the feed in the Feeds tab.
- Backup files contain your tokens and API keys in plain JSON. Keep them private.
- Free-tier limits: the pipeline sends at most 15 articles per cycle to the AI, spaced 2 seconds apart.
"# News-Now" 
