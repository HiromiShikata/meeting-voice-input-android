import pathlib
import re
import sys

root = pathlib.Path(sys.argv[1]) / "app/src/main"
service = root / "java/com/hiromishikata/meetingvoiceinput/adapter/accessibility/DictationAccessibilityService.kt"
source = service.read_text()
needle = "currentRecorder.read(buffer, 0, buffer.size)"
assert source.count(needle) == 1
service.write_text(source.replace(needle, "com.hiromishikata.meetingvoiceinput.ProbeMic.read(this, buffer)"))
(root / "java/com/hiromishikata/meetingvoiceinput/ProbeMic.kt").write_text("""package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.os.SystemClock
import android.util.Log

object ProbeMic {
    private var pcm: ByteArray? = null
    private var startedAt = 0L
    private var position = 0L
    private var loggedSecond = -1L
    private var played = false

    fun read(context: Context, buffer: ByteArray): Int {
        val audio = pcm ?: context.assets.open("probe.pcm").readBytes().also { pcm = it }
        val now = SystemClock.elapsedRealtime()
        if (startedAt == 0L) startedAt = now
        val live = (now - startedAt) * 32
        if (live - position > 6400) {
            Log.i("ProbeMic", "PROBE mic skipped from=$position to=${live - 6400}")
            position = live - 6400
        }
        val count = minOf(buffer.size, 3200) and 1.inv()
        val wait = (position + count) / 32 - (now - startedAt)
        if (wait > 0) Thread.sleep(wait)
        for (index in 0 until count) {
            val at = position + index
            buffer[index] = if (at < audio.size) audio[at.toInt()] else 0
        }
        position += count
        if (position / 32000 != loggedSecond) {
            loggedSecond = position / 32000
            Log.i("ProbeMic", "PROBE mic position=$position of=${audio.size}")
        }
        if (!played && position >= audio.size) {
            played = true
            Log.i("ProbeMic", "PROBE audio played")
        }
        return count
    }

    fun result(kind: String, values: List<String>?) {
        val text = values?.firstOrNull().orEmpty()
        val escaped = text.map { "\\\\u%04x".format(it.code) }.joinToString("")
        Log.i("ProbeMic", "PROBE result kind=$kind length=${text.length} text=$escaped")
    }
}
""")
stop = "private fun stopRecorder() {\n"
source = service.read_text()
if source.count(stop) == 1:
    service.write_text(source.replace(stop, stop + '        android.util.Log.i("ProbeMic", "PROBE stop total")\n'))
source = service.read_text()
source, hooked = re.subn(
    r"override fun (onResults|onPartialResults|onSegmentResults)\((\w+): Bundle\??\) \{",
    lambda m: m.group(0) + ' com.hiromishikata.meetingvoiceinput.ProbeMic.result("%s", %s?.getStringArrayList("results_recognition"));' % (m.group(1), m.group(2)),
    source,
)
assert hooked >= 2
tapped = "private fun stopDictation() {"
assert source.count(tapped) == 1
service.write_text(source.replace(tapped, tapped + ' android.util.Log.i("ProbeMic", "PROBE stop tapped");'))
assets = root / "assets"
assets.mkdir(exist_ok=True)
(assets / "probe.pcm").write_bytes(pathlib.Path(sys.argv[2]).read_bytes())
