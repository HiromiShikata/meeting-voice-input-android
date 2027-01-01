import sys
from pathlib import Path

root = Path(sys.argv[1])
kind = sys.argv[2]
package = root / "app/src/main/java/com/hiromishikata/meetingvoiceinput"


def replace(path, old, new):
    text = path.read_text()
    if old not in text:
        raise SystemExit(f"patch: seam not found in {path}: {old[:60]}")
    path.write_text(text.replace(old, new, 1))


replace(
    package / "domain/ReleaseAssetSelector.kt",
    '"https://api.github.com/repos/$owner/$repo/releases?per_page=100"',
    '"http://10.0.2.2:8080/repos/$owner/$repo/releases?per_page=100"',
)
replace(root / "app/src/main/AndroidManifest.xml", "<application ", '<application android:usesCleartextTraffic="true" ')

if kind == "new":
    sessions = package / "adapter/accessibility/SpeechSessions.kt"
    text = sessions.read_text()
    start = text.index("object AndroidSpeechSessions : SpeechSessions {")
    fake = '''object AndroidSpeechSessions : SpeechSessions {
    private var delivered = false

    override fun isAvailable(context: Context): Boolean = true

    override fun create(context: Context, listener: RecognitionListener): SpeechSession {
        var current = listener
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        fun bundle(value: String) = android.os.Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(value))
        }
        return object : SpeechSession {
            override fun start(intent: Intent) {
                val target = current
                val audio = intent.getParcelableExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE, android.os.ParcelFileDescriptor::class.java)!!.dup()
                Thread {
                    var total = 0
                    var sent = false
                    android.os.ParcelFileDescriptor.AutoCloseInputStream(audio).use { input ->
                        val buffer = ByteArray(3200)
                        while (true) {
                            val count = runCatching { input.read(buffer) }.getOrDefault(-1)
                            if (count < 0) break
                            total += count
                            if (!delivered && total >= 64000) {
                                delivered = true
                                sent = true
                                handler.post {
                                    target.onBeginningOfSpeech()
                                    target.onResults(bundle("hello from the emulator proof"))
                                }
                            }
                        }
                    }
                    if (!sent) handler.post { target.onResults(bundle("")) }
                }.start()
            }

            override fun finish() = Unit
            override fun destroy() = Unit
            override fun useListener(listener: RecognitionListener) {
                current = listener
            }
        }
    }
}
'''
    sessions.write_text(text[:start] + fake)
    replace(
        package / "adapter/storage/SetupGuidanceStateReader.kt",
        "speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context),",
        "speechRecognitionAvailable = true,",
    )
