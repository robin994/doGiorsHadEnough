package it.dogior.hadEnough

import org.junit.Assert.*
import org.junit.Test

class TvMetadataTest {
    private val italy = "https://example.invalid/epg_ripper_IT1.xml.gz"
    private val uk = "https://example.invalid/epg_ripper_UK1.xml.gz"
    private val france = "https://example.invalid/epg_ripper_FR1.xml.gz"
    private val rakuten = "https://example.invalid/epg_ripper_RAKUTEN_IT1.xml.gz"

    @Test fun preservesQuotedAttributesAndSelectsCountryGuide() {
        val text = """#EXTM3U x-tvg-url="$italy, $uk, $france, $rakuten, https://example.invalid/world.xml"
            |#EXTINF:-1 tvg-id="Rai1.it" tvg-name="Rai 1 HD" tvg-country="IT" tvg-chno="1" group-title="Italy, National",Rai 1, HD
            |#EXTVLCOPT:http-user-agent=Test Agent
            |https://example.invalid/channel.m3u8
            |#EXTINF:-1 tvg-id="BBCOne.uk",BBC One
            |https://example.invalid/bbc.m3u8
        """.trimMargin()
        val playlist = IptvPlaylistParser().parseM3U(text)
        assertEquals(2, playlist.items.size)
        assertEquals(5, playlist.guideUrls.size)
        val channel = playlist.items.first()
        assertEquals("Rai 1, HD", channel.title)
        assertEquals("Italy, National", channel.attributes["group-title"])
        assertEquals("Test Agent", channel.userAgent)
        val metadata = NextTvMetadata.channel(channel, playlist.guideUrls)
        assertEquals("Rai1.it", metadata.epgId)
        assertEquals("Rai 1 HD", metadata.epgName)
        assertEquals("IT", metadata.country)
        assertEquals(1, metadata.number)
        assertEquals(listOf(italy, rakuten), metadata.guideUrls)
        val british = NextTvMetadata.channel(playlist.items.last(), playlist.guideUrls)
        assertEquals("GB", british.country)
        assertEquals(listOf(uk), british.guideUrls)
    }

    @Test fun keepsExplicitGuideAndSkipsIncompleteRecords() {
        val guide = "https://example.invalid/guide.xml"
        val playlist = IptvPlaylistParser().parseM3U("""#EXTM3U url-tvg="$guide"
            |#EXTVLCOPT:http-user-agent=orphan
            |#EXTINF:-1,Missing URL
            |#EXTINF:-1 tvg-name="Local channel",Local channel
            |https://example.invalid/stream
        """.trimMargin())
        assertEquals(1, playlist.items.size)
        assertEquals(listOf(guide), NextTvMetadata.channel(playlist.items.single(), playlist.guideUrls).guideUrls)
        assertTrue(NextTvMetadata.channel(playlist.items.single(), listOf("http://example.invalid/guide.xml")).guideUrls.isEmpty())
    }
}
