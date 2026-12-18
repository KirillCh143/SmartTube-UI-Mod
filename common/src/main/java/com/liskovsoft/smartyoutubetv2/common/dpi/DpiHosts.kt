package com.liskovsoft.smartyoutubetv2.common.dpi

import java.util.Locale

/**
 * Domains (with subdomains) whose connections are bypassed.
 */
class DpiHosts(domains: Collection<String>) {
    private val suffixes: Set<String> = domains.map { it.trim().lowercase(Locale.US).trimStart('.') }.filter { it.isNotEmpty() }.toSet()

    fun matches(host: String?): Boolean {
        if (host.isNullOrEmpty()) {
            return false
        }

        var name = host.lowercase(Locale.US).trimEnd('.')

        while (true) {
            if (name in suffixes) {
                return true
            }

            val dot = name.indexOf('.')

            if (dot < 0) {
                return false
            }

            name = name.substring(dot + 1)
        }
    }

    companion object {
        @JvmField
        val YOUTUBE = DpiHosts(
            listOf(
                "youtube.com",
                "googlevideo.com",
                "youtubei.googleapis.com",
                "youtube.googleapis.com",
                "ytimg.com",
                "ggpht.com",
                "youtu.be",
                "youtube-nocookie.com",
                "googleusercontent.com",
                "youtubekids.com"
            )
        )
    }
}
