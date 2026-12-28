# meeting-voice-input-android

An Android app that inserts Japanese speech into a text field during a meeting.

## Setup

1. Download and install the APK from a GitHub Release.
2. Open the app and select "Allow microphone, notifications and unknown app installs".
3. While the accessibility service is off, the app shows the remaining steps. Use "Open app info" and select "Allow restricted settings" from its menu if Android shows "Restricted setting", then use "Open accessibility settings" to turn on "Use Meeting Voice Input".
4. Optional: enter a GitHub token in the app's "Update token" field only if the app reports that GitHub rejected the update token. Updates work without a token.
5. During a meeting, tap the microphone button on the screen to start voice input and tap it again to stop.

If the voice input target does not support text setting, the app switches to paste. This replaces the clipboard contents with the text being pasted.

The app follows the device's light or dark theme. The main screen shows the installed version, the time and result of the last update check, and a "Check for updates now" button that runs the same check immediately.

The minimum version in a setup link is used once for the update check and is not stored.

## Setup link

The setup link page is at https://hiromishikata.github.io/meeting-voice-input-android/. Values go after `#` in the URL. Supported values are `updateCheckTimeUtc` (HH:MM, UTC, 24-hour) and `minimumVersionCode` (positive integer). The page never accepts an update token.

Example: https://hiromishikata.github.io/meeting-voice-input-android/#updateCheckTimeUtc=11:30
