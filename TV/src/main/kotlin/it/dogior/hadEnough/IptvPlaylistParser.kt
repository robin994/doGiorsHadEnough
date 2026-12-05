package it.dogior.hadEnough

import java.io.InputStream
import java.util.Locale

class IptvPlaylistParser {
    /**
     * Parse M3U8 string into [Playlist]
     *
     * @param content M3U8 content string.
     * @throws PlaylistParserException if an error occurs.
     */
    fun parseM3U(content: String): Playlist {
        return parseM3U(content.byteInputStream())
    }

    /**
     * Parse M3U8 content [InputStream] into [Playlist]
     *
     * @param input Stream of input data.
     * @throws PlaylistParserException if an error occurs.
     */
    @Throws(PlaylistParserException::class)
    fun parseM3U(input: InputStream): Playlist {
        val reader = input.bufferedReader()
        val header = reader.readLine()?.removePrefix("\uFEFF")?.trim().orEmpty()
        if (!header.isExtendedM3u()) {
            throw PlaylistParserException.InvalidHeader()
        }
        val headerAttributes = attributes(header.removePrefix(EXT_M3U))
        val guideUrls = listOf("x-tvg-url", "url-tvg", "tvg-url")
            .flatMap { headerAttributes[it].orEmpty().split(',') }
            .map(String::trim).filter(String::isNotBlank).distinct()

        val playlistItems: MutableList<TVChannel> = mutableListOf()
        var current: TVChannel? = null

        var line: String? = reader.readLine()

        while (line != null) {
            if (line.isNotEmpty()) {
                if (line.startsWith(EXT_INF)) {
                    val separator = titleSeparator(line)
                    val title = if (separator >= 0) line.substring(separator + 1).replaceQuotesAndTrim() else null
                    val attributes = attributes(if (separator >= 0) line.substring(0, separator) else line)
                    current = TVChannel(title, attributes)
                } else if (line.startsWith(EXT_VLC_OPT)) {
                    val item = current
                    if (item != null) {
                        val userAgent = line.getTagValue("http-user-agent")
                        val referrer = line.getTagValue("http-referrer")
                        val headers = if (referrer != null) {
                            item.headers + mapOf("referrer" to referrer)
                        } else item.headers
                        current = item.copy(userAgent = userAgent ?: item.userAgent, headers = headers)
                    }
                } else {
                    if (!line.startsWith("#")) {
                        val item = current
                        if (item != null) {
                            val url = line.getUrl()
                            val userAgent = line.getUrlParameter("user-agent")
                            val referrer = line.getUrlParameter("referer")
                            val urlHeaders = if (referrer != null) {
                                item.headers + mapOf("referrer" to referrer)
                            } else item.headers
                            playlistItems.add(item.copy(
                                url = url,
                                headers = item.headers + urlHeaders,
                                userAgent = userAgent ?: item.userAgent
                            ))
                            current = null
                        }
                    }
                }
            }

            line = reader.readLine()
        }
        return Playlist(playlistItems, guideUrls)
    }

    /**
     * Replace "" (quotes) from given string.
     */
    private fun String.replaceQuotesAndTrim(): String {
        return replace("\"", "").trim()
    }

    /**
     * Check if given content is valid M3U8 playlist.
     */
    private fun String.isExtendedM3u(): Boolean = startsWith(EXT_M3U)

    /**
     * Get title of media.
     *
     * Example:-
     *
     * Input:
     * ```
     * #EXTINF:-1 tvg-id="1234" group-title="Kids" tvg-logo="url/to/logo", Title
     * ```
     * Result: Title
     */
    private fun titleSeparator(line: String): Int {
        var quoted = false
        for (i in line.indices) {
            if (line[i] == '"') quoted = !quoted
            if (line[i] == ',' && !quoted) return i
        }
        return -1
    }

    /**
     * Get media url.
     *
     * Example:-
     *
     * Input:
     * ```
     * https://example.com/sample.m3u8|user-agent="Custom"
     * ```
     * Result: https://example.com/sample.m3u8
     */
    private fun String.getUrl(): String? {
        return split("|").firstOrNull()?.replaceQuotesAndTrim()
    }


    /**
     * Get url parameter with key.
     *
     * Example:-
     *
     * Input:
     * ```
     * http://192.54.104.122:8080/d/abcdef/video.mp4|User-Agent=Mozilla&Referer=CustomReferrer
     * ```
     * If given key is `user-agent`, then
     *
     * Result: Mozilla
     */
    private fun String.getUrlParameter(key: String): String? {
        val urlRegex = Regex("^(.*)\\|", RegexOption.IGNORE_CASE)
        val keyRegex = Regex("$key=(\\w[^&]*)", RegexOption.IGNORE_CASE)
        val paramsString = replace(urlRegex, "").replaceQuotesAndTrim()
        return keyRegex.find(paramsString)?.groups?.get(1)?.value
    }

    /**
     * Get attributes from `#EXTINF` tag as Map<String, String>.
     *
     * Example:-
     *
     * Input:
     * ```
     * #EXTINF:-1 tvg-id="1234" group-title="Kids" tvg-logo="url/to/logo", Title
     * ```
     * Result will be equivalent to kotlin map:
     * ```Kotlin
     * mapOf(
     *   "tvg-id" to "1234",
     *   "group-title" to "Kids",
     *   "tvg-logo" to "url/to/logo"
     *)
     * ```
     */
    private fun attributes(value: String): Map<String, String> =
        ATTRIBUTE.findAll(value).associate { match ->
            match.groupValues[1].lowercase(Locale.ROOT) to
                (match.groups[2]?.value ?: match.groupValues[3]).trim()
        }

    /**
     * Get value from a tag.
     *
     * Example:-
     *
     * Input:
     * ```
     * #EXTVLCOPT:http-referrer=http://example.com/
     * ```
     * Result: http://example.com/
     */
    private fun String.getTagValue(key: String): String? {
        val keyRegex = Regex("$key=(.*)", RegexOption.IGNORE_CASE)
        return keyRegex.find(this)?.groups?.get(1)?.value?.replaceQuotesAndTrim()
    }

    companion object {
        const val EXT_M3U = "#EXTM3U"
        const val EXT_INF = "#EXTINF"
        const val EXT_VLC_OPT = "#EXTVLCOPT"
        private val ATTRIBUTE = Regex("([A-Za-z0-9_-]+)\\s*=\\s*(?:\"([^\"]*)\"|([^\\s,]+))")
    }

}

/**
 * Exception thrown when an error occurs while parsing playlist.
 */
sealed class PlaylistParserException(message: String) : Exception(message) {
    /**
     * Exception thrown if given file content is not valid.
     */
    class InvalidHeader :
        PlaylistParserException("Invalid file header. Header doesn't start with #EXTM3U")

}
