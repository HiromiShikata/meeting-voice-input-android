package com.hiromishikata.meetingvoiceinput.adapter.update

import com.hiromishikata.meetingvoiceinput.domain.ReleaseInfo
import com.hiromishikata.meetingvoiceinput.domain.ReleaseWithAsset
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ReleaseJsonParserTest {
    @Test
    fun parseCases() {
        val cases = arrayOf(
            ParseCase(
                """[]""",
                emptyList()
            ),
            ParseCase(
                """[{"tag_name":"v3","body":"notes","assets":[{"name":"meeting-voice-input-3.apk","url":"https://api.example/assets/3"}]}]""",
                listOf(ReleaseWithAsset(ReleaseInfo(3, "v3", "notes"), "https://api.example/assets/3"))
            ),
            ParseCase(
                """[{"tag_name":"v3","body":null,"assets":[{"name":"meeting-voice-input-3.apk","url":"https://api.example/assets/3"}]}]""",
                listOf(ReleaseWithAsset(ReleaseInfo(3, "v3", ""), "https://api.example/assets/3"))
            ),
            ParseCase(
                """[{"tag_name":"v3","body":"notes","assets":[{"name":"other.txt","url":"https://api.example/assets/3"}]}]""",
                emptyList()
            ),
            ParseCase(
                """[{"tag_name":"v4","body":"four","assets":[{"name":"meeting-voice-input-4.apk","url":"https://api.example/assets/4"}]},{"tag_name":"v2","body":"two","assets":[{"name":"other.txt","url":"https://api.example/assets/2"}]}]""",
                listOf(ReleaseWithAsset(ReleaseInfo(4, "v4", "four"), "https://api.example/assets/4"))
            ),
            ParseCase(
                """[{"tag_name":"3","body":"notes","assets":[{"name":"meeting-voice-input-3.apk","url":"https://api.example/assets/3"}]}]""",
                emptyList()
            ),
            ParseCase(
                """[{"tag_name":"v5","body":"notes","assets":[{"name":"meeting-voice-input-5.apk","url":""}]}]""",
                emptyList()
            ),
            ParseCase(
                """[{"tag_name":"v3","body":"notes"}]""",
                emptyList()
            )
        )

        cases.forEach { case ->
            assertEquals(case.expected, ReleaseJsonParser.parse(case.json))
        }
    }

    @Test
    fun malformedTopLevelJsonThrowsJsonException() {
        try {
            ReleaseJsonParser.parse("{")
            fail()
        } catch (_: JSONException) {
        }
    }

    private data class ParseCase(
        val json: String,
        val expected: List<ReleaseWithAsset>
    )
}
