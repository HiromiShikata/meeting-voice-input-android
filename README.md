# meeting-voice-input-android

An Android app that inserts Japanese speech into a text field during a meeting.

## Setup

1. Download and install the APK from a GitHub Release.
2. Open the app and select "Allow microphone, notifications and unknown app installs".
3. Select "Open accessibility settings" and enable the meeting voice input service. If Android shows "Controlled by Restricted Setting", select the app, then use the app info menu to select "Allow restricted settings" before enabling it.
4. Enter the GitHub update token in the app's "Update token" field on the main screen and save the settings. The token is stored in the app's private storage and is never displayed in full.
5. During a meeting, tap the microphone button on the screen to start voice input and tap it again to stop.

If the voice input target does not support text setting, the app switches to paste. This replaces the clipboard contents with the text being pasted.

The minimum version in a setup link is used once for the update check and is not stored.
