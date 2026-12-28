package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioBacklogTest {
    @Test
    fun takesBytesInAppendOrder() {
        val backlog = AudioBacklog(8)
        backlog.append(byteArrayOf(1, 2, 3), 0, 3)
        backlog.append(byteArrayOf(4, 5, 6), 0, 3)

        assertEquals(listOf<Byte>(1, 2, 3, 4), backlog.take(4).toList())
        assertEquals(2, backlog.size)
        assertEquals(listOf<Byte>(5, 6), backlog.take(8).toList())
    }

    @Test
    fun dropsOldestBytesWhenCapacityIsExceeded() {
        val backlog = AudioBacklog(4)
        backlog.append(byteArrayOf(1, 2, 3), 0, 3)
        backlog.append(byteArrayOf(4, 5, 6), 0, 3)

        assertEquals(listOf<Byte>(3, 4, 5, 6), backlog.take(8).toList())
        assertEquals(2L, backlog.droppedBytes)
    }

    @Test
    fun returnsBytesToTheFrontWithoutReordering() {
        val backlog = AudioBacklog(8)
        backlog.append(byteArrayOf(3, 4), 0, 2)
        backlog.returnToFront(byteArrayOf(1, 2))

        assertEquals(listOf<Byte>(1, 2, 3, 4), backlog.take(8).toList())
    }

    @Test
    fun ignoresEmptyOperations() {
        val backlog = AudioBacklog(4)
        backlog.append(byteArrayOf(1), 1, 0)
        backlog.returnToFront(byteArrayOf())

        assertEquals(0, backlog.size)
        assertEquals(0, backlog.take(0).size)
    }
}
