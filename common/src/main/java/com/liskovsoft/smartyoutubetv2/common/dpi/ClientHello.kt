package com.liskovsoft.smartyoutubetv2.common.dpi

/**
 * Parsing of the TLS ClientHello. [body] is the payload of the first TLS record (the handshake message).
 */
internal object ClientHello {
    const val RECORD_HEADER_SIZE = 5
    const val CONTENT_HANDSHAKE = 0x16
    private const val HANDSHAKE_CLIENT_HELLO = 0x01
    private const val EXT_SERVER_NAME = 0

    fun isHandshake(header: ByteArray): Boolean = (header[0].toInt() and 0xFF) == CONTENT_HANDSHAKE

    fun isClientHello(body: ByteArray): Boolean = body.isNotEmpty() && (body[0].toInt() and 0xFF) == HANDSHAKE_CLIENT_HELLO

    fun recordLength(header: ByteArray): Int = (u8(header, 3) shl 8) or u8(header, 4)

    /**
     * The host name inside [body], by the ClientHello structure.
     * @return [start, end) or null if there is no server_name extension or the message is malformed
     */
    fun findSni(body: ByteArray): IntArray? {
        try {
            var p = 4 + 2 + 32 // handshake header, client version, random
            p += 1 + u8(body, p) // session id
            p += 2 + u16(body, p) // cipher suites
            p += 1 + u8(body, p) // compression methods
            val extEnd = minOf(p + 2 + u16(body, p), body.size)
            p += 2

            while (p + 4 <= extEnd) {
                val type = u16(body, p)
                val len = u16(body, p + 2)

                if (type == EXT_SERVER_NAME) {
                    // list length (2), name type (1), name length (2), name
                    val nameLen = u16(body, p + 7)
                    val start = p + 9
                    val end = start + nameLen
                    return if (nameLen > 0 && end <= body.size) intArrayOf(start, end) else null
                }

                p += 4 + len
            }
        } catch (e: IndexOutOfBoundsException) {
            // malformed
        }

        return null
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private fun u16(b: ByteArray, i: Int): Int = (u8(b, i) shl 8) or u8(b, i + 1)
}
