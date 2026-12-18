package com.liskovsoft.smartyoutubetv2.common.dpi

import kotlin.random.Random

/** A piece of data that is written to the socket with one write */
internal class Segment(
    val data: ByteArray,
    /** Sent with TTL=1 (disorder) */
    val lowTtl: Boolean = false,
    /** An urgent (OOB) byte is sent after the data */
    val urgentAfter: Boolean = false
)

/**
 * Turns the first TLS record (ClientHello) into the segments to send, according to the strategy.
 */
internal object HelloSplitter {
    fun split(header: ByteArray, body: ByteArray, strategy: DpiStrategy, random: Random = Random.Default): List<Segment> {
        val sni = ClientHello.findSni(body)
        val cuts = recordCuts(body.size, sni, strategy.records, random)
        val stream = buildRecords(header, body, cuts, strategy.records == RecordSplit.RANDOM, random)

        // Position of a body byte in the output stream: each record adds a header before it
        fun streamIndex(bodyIndex: Int): Int = bodyIndex + ClientHello.RECORD_HEADER_SIZE * (1 + cuts.count { it <= bodyIndex })

        val point = when (strategy.point) {
            TcpPoint.FIRST_BYTE -> 1
            TcpPoint.SNI_MIDDLE -> if (sni != null) streamIndex(sni[0] + (sni[1] - sni[0]) / 2) else 1
        }.coerceIn(1, stream.size - 1)

        val first = stream.copyOfRange(0, point)
        val rest = stream.copyOfRange(point, stream.size)

        return when (strategy.tcp) {
            TcpTrick.NONE -> listOf(Segment(stream))
            TcpTrick.SPLIT -> listOf(Segment(first), Segment(rest))
            TcpTrick.DISORDER -> listOf(Segment(first, lowTtl = true), Segment(rest))
            TcpTrick.OOB -> listOf(Segment(first, urgentAfter = true), Segment(rest))
            TcpTrick.DISOOB -> listOf(Segment(first, lowTtl = true, urgentAfter = true), Segment(rest))
        }
    }

    /** Body offsets where a new record starts, ascending, inside (0, size) */
    private fun recordCuts(size: Int, sni: IntArray?, split: RecordSplit, random: Random): List<Int> {
        val cuts = ArrayList<Int>()

        when (split) {
            RecordSplit.NONE -> {}
            RecordSplit.ALL_BYTES -> for (i in 1 until size) cuts.add(i)
            RecordSplit.SNI_PAIRS -> if (sni != null) {
                var i = sni[0]
                while (i < sni[1]) {
                    cuts.add(i)
                    i += 2
                }
                cuts.add(sni[1])
            } else {
                cuts.add(size / 2)
            }
            RecordSplit.SNI_MIDDLE -> cuts.add(if (sni != null) sni[0] + (sni[1] - sni[0]) / 2 else size / 2)
            RecordSplit.RANDOM -> {
                var i = 0
                while (i < size) {
                    i += 1 + random.nextInt(size - i)
                    cuts.add(i)
                }
            }
        }

        return cuts.filter { it in 1 until size }.distinct().sorted()
    }

    private fun buildRecords(header: ByteArray, body: ByteArray, cuts: List<Int>, randomVersion: Boolean, random: Random): ByteArray {
        val bounds = ArrayList<Int>(cuts.size + 2)
        bounds.add(0)
        bounds.addAll(cuts)
        bounds.add(body.size)

        val out = ByteArray(body.size + ClientHello.RECORD_HEADER_SIZE * (bounds.size - 1))
        var pos = 0

        for (i in 0 until bounds.size - 1) {
            val from = bounds[i]
            val len = bounds[i + 1] - from
            out[pos] = header[0]
            out[pos + 1] = header[1]
            out[pos + 2] = if (randomVersion) random.nextInt(256).toByte() else header[2]
            out[pos + 3] = (len ushr 8).toByte()
            out[pos + 4] = len.toByte()
            System.arraycopy(body, from, out, pos + ClientHello.RECORD_HEADER_SIZE, len)
            pos += ClientHello.RECORD_HEADER_SIZE + len
        }

        return out
    }
}
