# Wi-Fi Watchdog (Android 12+)

Checks internet access only while Wi-Fi is connected. If Wi-Fi shows connected but has no internet for 2 checks in a row, it turns Wi-Fi off, waits 5 seconds, turns it on, and waits 20 seconds.

## Requirements on the phone
1. Android 12 or newer.
2. Install **Shizuku** (free, from GitHub or Play Store) and start it once using Wireless debugging. Then allow Wi-Fi Watchdog in Shizuku. Android 10+ blocks normal apps from switching Wi-Fi, so this is required.

## Get the APK without Android Studio
1. Create a free GitHub account and a new repository. Upload all files in this folder, keeping the folder structure.
2. Open the repository's **Actions** tab, then **Build APK** → **Run workflow**.
3. When it finishes, download **WifiWatchdog-debug-apk** from the run's Artifacts section. Unzip it to get `app-debug.apk`.
4. Copy the APK to the phone and open it. Allow "Install unknown apps" for your file manager when asked.

## Use
- Enter the check interval in seconds (minimum 10) and tap **Turn monitoring ON**.
- A notification stays visible while monitoring runs.
- Tap **Turn monitoring OFF** to stop.

## Notes
- The check uses the Wi-Fi network itself, so a mobile-data connection does not hide a Wi-Fi problem.
- Shizuku access is lost after a phone restart unless you enable Shizuku's auto-start, so start it again after rebooting.
- This is a debug build, so it is for personal use only.
