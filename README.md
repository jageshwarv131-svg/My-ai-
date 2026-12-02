# NEXORA VOICE AI

Privacy-first bilingual (**Hindi + English**) native Android voice automation assistant built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and official Android system APIs.

## Key Features

- **Bilingual Voice Engine (`SpeechRecognizer` + `TextToSpeech`)**: Hindi (`hi-IN`), English (`en-IN`), and Auto-Detect mixed speech with live audio RMS waveform, retry/cancel handling, and spoken responses.
- **Modular Command Architecture**:
  - `VoiceRecognitionManager`, `CommandProcessor`, `CommandExecutor`, `AutomationManager`
  - `AppLauncher` (opens installed apps with Hindi/English aliases)
  - `FlashlightController` (`CameraManager.setTorchMode`)
  - `VolumeController` (`AudioManager` media volume)
  - `PhoneInfoManager` (real Battery, Network, Bluetooth, Date/Time & Settings intents)
  - `AccessibilityController` & `NexoraAccessibilityService` (manual consent, scroll up/down, back, home, recents, tap UI label, official screenshot, safe screen text reader — strictly blocking banking, UPI, OTP & password screens)
  - `NexoraNotificationListenerService` (optional, local-only notification reader)
  - `WakeWordForegroundService` (optional hands-free `"Hey Nexora"` foreground mic service with persistent notification & Stop button)
- **Custom Voice Commands & Local History**: Stored strictly on-device in Room SQLite and DataStore Preferences. Zero cloud backend, zero login, and no `INTERNET` permission.

---

## Smartphone-Only Workflow (No PC Required)

### 1. Push This Project to GitHub From Your Android Phone
1. Export/download the project ZIP from AI Studio (or use AI Studio's **Save to GitHub** button directly if connected).
2. If uploading manually via mobile Chrome/Brave:
   - Open [github.com](https://github.com) and tap **+** -> **New repository** (e.g., `nexora-voice-ai`), tap **Create repository**.
   - On your phone, extract the downloaded project ZIP using **Files by Google** or **ZArchiver** into a folder.
   - Or use a mobile Git app like **MGit** / **Termux** (`git init && git add . && git commit -m "Initial commit" && git push`) or upload files directly via GitHub Mobile / Desktop Site mode (`Request desktop site` -> **uploading an existing file**). Make sure `.github/workflows/android-build.yml` is included!

### 2. Build & Download the APK via GitHub Actions
1. Open your repository on GitHub in your mobile browser.
2. Tap the **Actions** tab.
3. Select **Build NEXORA VOICE AI APK** (runs automatically on every push to `main`/`master`, or tap **Run workflow**).
4. Once the green checkmark appears, scroll down to **Artifacts** and tap **nexora-voice-ai-debug-apk** to download the `.zip`.
5. Extract the `.zip` on your Vivo Y05 to get `app-debug.apk`.

### 3. Install on Vivo Y05 (Android 16)
1. Tap `app-debug.apk` in your phone's **Files** app.
2. When prompted, allow **Install unknown apps** for your file manager/browser.
3. Tap **Install**, then **Open** NEXORA VOICE AI.
4. *(Important for Android 13–16 Accessibility)*: If Android blocks the Accessibility toggle with *"Restricted setting"*, open **Settings > Apps > NEXORA VOICE AI > ⋮ (top-right 3 dots) > Allow restricted settings**, then return to **Settings > Accessibility > NEXORA VOICE AI** and turn it on.

### 4. Step-by-Step Testing Guide
1. **Onboarding & Microphone**: Complete onboarding and tap **Grant Microphone Access**.
2. **Test Hindi Commands** (speak or type in the dashboard input box):
   - `टॉर्च चालू करो` / `टॉर्च बंद करो` -> Verifies real rear camera flash toggle.
   - `बैटरी कितनी है?` -> Reads real battery % and charging status.
   - `आवाज कम करो` / `आवाज बढ़ाओ` -> Adjusts media volume with system slider UI.
   - `आज की तारीख बताओ` -> Speaks and displays current date & time in Hindi.
   - `व्हाट्सएप खोलो` / `सेटिंग्स खोलो` -> Launches WhatsApp or Android Settings.
3. **Test English Commands**:
   - `Turn on flashlight`, `Check battery status`, `Decrease volume`, `Open Wi-Fi settings`.
4. **Test Accessibility Automation** (after manually enabling Accessibility):
   - `स्क्रीन पर नीचे स्क्रॉल करो` / `Scroll down`, `वापस जाओ` / `Go back`, `Take screenshot`.
   - Tap **Stop All** (Emergency Stop) anytime to halt active actions immediately.
5. **Test Custom Commands**:
   - Go to **Commands** tab -> tap **+** -> Phrase: `Start my work` -> Pick an installed app + Greeting -> Save -> Say or type `Start my work`.
