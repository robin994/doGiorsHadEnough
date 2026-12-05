package it.dogior.hadEnough

import java.net.URI
import java.util.Locale

data class NextTvMetadataResponse(val version: Int = 1, val channels: List<NextTvChannelMetadata>)
data class NextTvChannelMetadata(
    val url: String,
    val epgId: String? = null,
    val epgName: String? = null,
    val country: String? = null,
    val number: Int? = null,
    val guideUrls: List<String> = emptyList(),
)

/** Free-TV repeats its worldwide EPG header on each playlist. Select only the channel's country. */
object NextTvMetadata {
    private val countryCodes = Locale.getISOCountries().toSet() + "XK"
    private fun country(value: String?): String? = value?.trim()?.uppercase(Locale.ROOT)
        ?.let { if (it == "UK") "GB" else it }?.takeIf { it in countryCodes }

    private fun guideUri(value: String): URI? = runCatching { URI(value) }.getOrNull()?.takeIf {
        it.scheme.equals("https", true) && it.host != null && it.userInfo == null && it.fragment == null
    }

    fun channel(channel: TVChannel, declared: List<String>): NextTvChannelMetadata {
        val attrs = channel.attributes
        val id = attrs["tvg-id"]?.trim()?.takeIf(String::isNotBlank)
        val country = country(attrs["tvg-country"]) ?: country(id?.substringAfterLast('.', ""))
        val urls = declared.distinct().filter { guideUri(it) != null }
        val code = if (country == "GB") "UK" else country
        val national = if (code == null) emptyList() else urls.filter { url ->
            val name = guideUri(url)?.path?.substringAfterLast('/').orEmpty()
            name.matches(Regex("epg_ripper_(?:RAKUTEN_)?${code}\\d+\\.xml(?:\\.gz)?", RegexOption.IGNORE_CASE))
        }.sortedBy { it.contains("RAKUTEN", ignoreCase = true) }
        val guides = if (national.isNotEmpty()) national else if (urls.size <= 4) urls else emptyList()
        return NextTvChannelMetadata(
            url = channel.url.orEmpty(), epgId = id,
            epgName = attrs["tvg-name"]?.trim()?.takeIf(String::isNotBlank),
            country = country, number = attrs["tvg-chno"]?.toIntOrNull()?.takeIf { it > 0 },
            guideUrls = guides.take(4),
        )
    }
}
