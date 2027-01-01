# meeting-voice-input-android

An Android app that inserts Japanese speech into a text field during a meeting.

## Setup

1. Download and install the APK from a GitHub Release.
2. Open the app and follow the one next step shown on the main screen. Return to the app after each OS screen; it will show the next step.
3. When setup is complete, the last screen is "Try voice input". Tap the floating microphone button at the right edge, say one sentence, and tap the button again to stop. After an update is installed, tap the "Update installed" notification to return to the app and finish setup.
4. On the "Voice input works" screen, tap "Settings" to configure update checks and an update token. Updates work without a token.
5. During a meeting, tap the microphone button on the screen to start voice input and tap it again to stop.

If the voice input target does not support text setting, the app switches to paste. This replaces the clipboard contents with the text being pasted.

The app follows the device's light or dark theme. The main screen shows exactly one next setup action, or a one-sentence speech test when setup is complete. Update settings are available from the small "Settings" link on the speech-test screen.

The minimum version in a setup link is used once for the update check and is not stored.

## Setup link

The setup link page is at https://hiromishikata.github.io/meeting-voice-input-android/. Values go after `#` in the URL. Supported values are `updateCheckTimeUtc` (HH:MM, UTC, 24-hour) and `minimumVersionCode` (positive integer). The page never accepts an update token.

Example: https://hiromishikata.github.io/meeting-voice-input-android/#updateCheckTimeUtc=11:30
