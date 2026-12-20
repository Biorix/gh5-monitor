package com.lumixmonitor.ptp

/** A USB read can contain part of a PTP container, or data followed by a response. */
internal class PtpBulkReader(
    private val packetSize: Int,
    private val transfer: (ByteArray, Int, Int) -> Int,
    private val onWait: (String) -> Unit = {},
    private val nanoTime: () -> Long = System::nanoTime,
    private val pause: (Long) -> Unit = Thread::sleep,
) {
    private val buffer = ByteArray(1024 * 1024)
    private var position = 0
    private var limit = 0
    private var zeroPackets = 0
    private var bufferedResponses = 0

    fun readContainer(
        maxBytes: Int,
        timeoutMs: Int,
        attempts: Int,
        retryImmediateFailures: Boolean = false,
    ): PtpContainer {
        val headerBytes = ByteArray(PtpContainer.HEADER_SIZE)
        readFully(headerBytes, timeoutMs, attempts, header = true, retryImmediateFailures = retryImmediateFailures)
        val header = PtpContainer.parseHeader(headerBytes)
        val payloadLength = header.length.toLong() - PtpContainer.HEADER_SIZE
        if (payloadLength < 0 || payloadLength > maxBytes ||
            header.length > PtpContainer.MAX_CONTAINER_BYTES) {
            throw PtpException("Invalid PTP container length: ${header.length}")
        }
        val payload = ByteArray(payloadLength.toInt())
        readFully(payload, timeoutMs, attempts, header = false, retryImmediateFailures = retryImmediateFailures)
        if (position < limit) {
            bufferedResponses++
            if (bufferedResponses <= 3 || bufferedResponses % 100 == 0) {
                onWait("PTP: buffered trailing USB data (${limit - position} bytes), occurrences: $bufferedResponses")
            }
        }
        return PtpContainer(header.type, header.code, header.transactionId, payload)
    }

    private fun readFully(
        target: ByteArray,
        timeoutMs: Int,
        attempts: Int,
        header: Boolean,
        retryImmediateFailures: Boolean,
    ) {
        var offset = 0
        while (offset < target.size) {
            if (position == limit) {
                val desired = if (header) 16 * 1024 else minOf(target.size - offset, buffer.size)
                val aligned = ((desired + packetSize - 1) / packetSize) * packetSize
                fill(minOf(aligned, buffer.size), timeoutMs, attempts, retryImmediateFailures)
            }
            val count = minOf(limit - position, target.size - offset)
            System.arraycopy(buffer, position, target, offset, count)
            position += count
            offset += count
        }
    }

    private fun fill(request: Int, timeoutMs: Int, attempts: Int, retryImmediateFailures: Boolean) {
        var failures = 0
        var emptyReads = 0
        var immediateRetries = 0
        while (true) {
            val start = nanoTime()
            val count = transfer(buffer, request, timeoutMs)
            val elapsedMs = (nanoTime() - start) / 1_000_000
            if (count > request) throw PtpException("USB returned more bytes than requested")
            if (count > 0) {
                if (elapsedMs >= 100) onWait("USB SLOW IN: $count/$request bytes in ${elapsedMs} ms")
                position = 0
                limit = count
                return
            }
            // A leftover zero-length USB packet is an end marker, not a timed-out transaction.
            if (count == 0 && ++emptyReads <= 8) {
                zeroPackets++
                if (zeroPackets <= 3 || zeroPackets % 100 == 0) {
                    onWait("USB ZLP: $zeroPackets, waited ${elapsedMs} ms")
                }
                continue
            }
            // Let transient host errors settle while the same PTP transaction remains open.
            if (retryImmediateFailures && count < 0 && elapsedMs < IMMEDIATE_FAILURE_MS &&
                immediateRetries < IMMEDIATE_RETRIES
            ) {
                immediateRetries++
                onWait("USB IN: $count bytes in ${elapsedMs} ms, delayed retry $immediateRetries/$IMMEDIATE_RETRIES")
                pause(RETRY_DELAY_MS)
                continue
            }
            failures++
            onWait("USB IN: $count bytes in ${elapsedMs} ms, attempt $failures/$attempts")
            if (failures >= attempts || emptyReads > 8) {
                throw PtpTimeoutException("Camera did not respond to USB IN (${elapsedMs} ms, $failures attempts)")
            }
        }
    }

    private companion object {
        const val IMMEDIATE_FAILURE_MS = 50L
        const val IMMEDIATE_RETRIES = 2
        const val RETRY_DELAY_MS = 40L
    }
}
