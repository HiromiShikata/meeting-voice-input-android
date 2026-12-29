package com.hiromishikata.meetingvoiceinput.domain

class AudioBacklog(private val capacityBytes: Int) {
    private val bytes = ArrayDeque<Byte>()

    init {
        require(capacityBytes > 0)
    }

    var droppedBytes: Long = 0
        private set

    val size: Int
        get() = synchronized(this) { bytes.size }

    val capacity: Int
        get() = capacityBytes

    fun append(data: ByteArray, offset: Int, count: Int) = synchronized(this) {
        if (count <= 0) return@synchronized
        require(offset >= 0 && count <= data.size - offset)
        data.copyOfRange(offset, offset + count).forEach(bytes::addLast)
        trimOldest()
    }

    fun take(maxBytes: Int): ByteArray = synchronized(this) {
        if (maxBytes <= 0 || bytes.isEmpty()) return@synchronized ByteArray(0)
        val result = ByteArray(minOf(maxBytes, bytes.size))
        result.indices.forEach { result[it] = bytes.removeFirst() }
        result
    }

    fun clear() = synchronized(this) {
        bytes.clear()
    }

    fun returnToFront(data: ByteArray) = synchronized(this) {
        if (data.isEmpty()) return@synchronized
        data.indices.reversed().forEach { bytes.addFirst(data[it]) }
        trimOldest()
    }

    private fun trimOldest() {
        while (bytes.size > capacityBytes) {
            bytes.removeFirst()
            droppedBytes += 1
        }
    }
}
