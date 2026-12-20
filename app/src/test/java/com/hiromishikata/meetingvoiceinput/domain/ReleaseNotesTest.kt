package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun returnsNewerReleasesInDescendingVersionOrder() {
        val releases = listOf(
            ReleaseInfo(12, "v12", "latest"),
            ReleaseInfo(8, "v8", "old"),
            ReleaseInfo(10, "v10", "new"),
            ReleaseInfo(10, "v10-repacked", "same version")
        )

        assertEquals(
            listOf(releases[0], releases[2], releases[3]),
            ReleaseNotes.newerThan(9, releases)
        )
        assertEquals(emptyList<ReleaseInfo>(), ReleaseNotes.newerThan(12, releases))
    }
}
