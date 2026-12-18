package com.liskovsoft.smartyoutubetv2.common.dpi

import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.net.Inet6Address
import java.net.Socket

/**
 * TTL (hop limit) of the outgoing packets of a socket. Needs API 21+.
 */
internal object SocketTtl {
    /** The system default */
    const val DEFAULT = -1

    @JvmStatic
    val isSupported: Boolean
        get() = Build.VERSION.SDK_INT >= 21

    /** @return false if not supported or failed */
    fun set(socket: Socket, ttl: Int): Boolean {
        if (!isSupported) {
            return false
        }

        return try {
            // The duplicate shares the socket with the original one
            ParcelFileDescriptor.fromSocket(socket).use { pfd ->
                if (socket.inetAddress is Inet6Address) {
                    Os.setsockoptInt(pfd.fileDescriptor, OsConstants.IPPROTO_IPV6, OsConstants.IPV6_UNICAST_HOPS, ttl)
                } else {
                    Os.setsockoptInt(pfd.fileDescriptor, OsConstants.IPPROTO_IP, OsConstants.IP_TTL, ttl)
                }
            }
            true
        } catch (e: Throwable) {
            false
        }
    }
}
