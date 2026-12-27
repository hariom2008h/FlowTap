# FlowTap — Native Google Material 3 Android Shortcuts App

Visual sentence-block automation & scripting app for Android built with **100% Jetpack Compose Material 3** (Google Home / Pixel tonal style, zero OEM drift).

## Build APK directly on GitHub (No Laptop Required)
1. Create a new GitHub repository and upload all files from this ZIP (keep `.github/workflows/build-apk.yml` at the repo root).
2. Open the **Actions** tab → click **Build FlowTap Android APK** → **Run workflow** (or it triggers automatically on push to `main`).
3. Once green (~2–3 min), download **FlowTap-debug-apk** from the Artifacts section and install on your Android phone.
4. To auto-publish a GitHub Release, push a tag like `v1.0.0`.

## Highlights
- **Locked Google Material 3 UI:** Borderless tonal surfaces (`#FFFFFF`, `#F0F4F9`, `#D3E3FD`, `#C2E7FF`, `#0B57D0`), Dynamic Color disabled, `forceDarkAllowed="false"`, font-scale clamp (`0.85f..1.25f`).
- **Sentence Card Editor:** Tappable parameter pills, AI Hinglish/English prompt bar, Magic Variables (`[Clipboard]`, `[Battery %]`, `[Time]`, `[Notification]`), Move Up/Down, Undo Snackbar, Unsaved Changes dialog, and Live Step-by-Step Test Runner.
- **Real Android Engine:** Volume, Open App, Open URL / WhatsApp Direct, Copy to Clipboard, Speak Text (TTS), Regex Extract, `If` Conditions, HTTP GET/POST Webhooks, plus `AccessibilityService` (App Open trigger) and `NotificationListenerService` (UPI/SMS trigger).
