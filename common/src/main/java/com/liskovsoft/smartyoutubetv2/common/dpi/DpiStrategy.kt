package com.liskovsoft.smartyoutubetv2.common.dpi

/** How the ClientHello is cut into TLS records */
enum class RecordSplit {
    /** One record, as sent by the client */
    NONE,
    /** Every byte of the ClientHello is a separate record */
    ALL_BYTES,
    /** Records before the host name, the host name by 2 bytes, after the host name */
    SNI_PAIRS,
    /** One cut in the middle of the host name */
    SNI_MIDDLE,
    /** Records of random length (and a random record version byte) */
    RANDOM
}

/** What is done on the TCP level with the (already cut) first data */
enum class TcpTrick {
    NONE,
    /** The data before the point goes in its own TCP segment */
    SPLIT,
    /** The data before the point goes with TTL=1, dies on the way and is retransmitted after the rest */
    DISORDER,
    /** One extra urgent (out of band) byte after the point: the server drops it, DPI may not */
    OOB,
    /** DISORDER + OOB */
    DISOOB
}

/** Where the TCP trick is applied */
enum class TcpPoint {
    FIRST_BYTE,
    SNI_MIDDLE
}

/**
 * Bypass strategies. They are alternatives: one strategy is applied to a connection.<br/>
 * The id is persisted, don't change it. New strategies get new ids.
 */
enum class DpiStrategy(
    val id: Int,
    val records: RecordSplit,
    val tcp: TcpTrick = TcpTrick.NONE,
    val point: TcpPoint = TcpPoint.FIRST_BYTE
) {
    ALL_BYTES(1, RecordSplit.ALL_BYTES),
    ALL_BYTES_SPLIT(2, RecordSplit.ALL_BYTES, TcpTrick.SPLIT),
    ALL_BYTES_DISORDER(3, RecordSplit.ALL_BYTES, TcpTrick.DISORDER),
    SNI_PAIRS_DISORDER(4, RecordSplit.SNI_PAIRS, TcpTrick.DISORDER),
    SNI_PAIRS(5, RecordSplit.SNI_PAIRS),
    SNI_RECORD(6, RecordSplit.SNI_MIDDLE),
    SNI_RECORD_DISORDER(7, RecordSplit.SNI_MIDDLE, TcpTrick.DISORDER),
    RANDOM_RECORDS(8, RecordSplit.RANDOM),
    SPLIT_SNI(9, RecordSplit.NONE, TcpTrick.SPLIT, TcpPoint.SNI_MIDDLE),
    DISORDER_FIRST(10, RecordSplit.NONE, TcpTrick.DISORDER),
    DISORDER_SNI(11, RecordSplit.NONE, TcpTrick.DISORDER, TcpPoint.SNI_MIDDLE),
    OOB_SNI(12, RecordSplit.NONE, TcpTrick.OOB, TcpPoint.SNI_MIDDLE),
    DISOOB_SNI(13, RecordSplit.NONE, TcpTrick.DISOOB, TcpPoint.SNI_MIDDLE);

    companion object {
        @JvmField
        val DEFAULT = ALL_BYTES

        @JvmStatic
        fun fromId(id: Int): DpiStrategy? = values().firstOrNull { it.id == id }
    }
}
