package download.m3u8

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

class HttpM3u8PlaylistInspectorTest {
    private lateinit var server: HttpServer
    private var baseUrl: String = ""
    private var lastReferer: String? = null
    private var lastUserAgent: String? = null

    @BeforeEach
    fun setUp() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}"

        server.createContext("/media.m3u8") { exchange ->
            lastReferer = exchange.requestHeaders.getFirst("Referer")
            lastUserAgent = exchange.requestHeaders.getFirst("User-Agent")
            val body = "#EXTM3U\n#EXTINF:5.5,\nseg1.ts\n#EXTINF:4.5,\nseg2.ts\n#EXT-X-ENDLIST\n"
            send(exchange, 200, body)
        }

        server.createContext("/master-muxed.m3u8") { exchange ->
            val body = """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=640x360
                variants/low.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080
                variants/high.m3u8
            """.trimIndent()
            send(exchange, 200, body)
        }

        server.createContext("/variants/high.m3u8") { exchange ->
            val body = "#EXTM3U\n#EXTINF:10.0,\nseg0.ts\n#EXTINF:12.5,\nseg1.ts\n"
            send(exchange, 200, body)
        }

        server.createContext("/master-renditions.m3u8") { exchange ->
            val body = """
                #EXTM3U
                #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a1",NAME="Main",URI="audio.m3u8"
                #EXT-X-STREAM-INF:BANDWIDTH=900000,AUDIO="a1"
                variants/low.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=6000000,AUDIO="a1"
                variants/high.m3u8
            """.trimIndent()
            send(exchange, 200, body)
        }

        server.createContext("/redirect-master") { exchange ->
            exchange.responseHeaders.set("Location", "$baseUrl/nested/master.m3u8")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }

        server.createContext("/nested/master.m3u8") { exchange ->
            val body = """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=2000000
                sub/playlist.m3u8
            """.trimIndent()
            send(exchange, 200, body)
        }

        server.createContext("/nested/sub/playlist.m3u8") { exchange ->
            send(exchange, 200, "#EXTM3U\n#EXTINF:7.0,\nseg0.ts\n")
        }

        server.createContext("/missing.m3u8") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }

        server.createContext("/hls4/2160p.av1.mp4/index-v1-a1.m3u8") { exchange ->
            send(exchange, 200, "#EXTM3U\n#EXTINF:8.0,\nseg-1-v1-a1.m4s\n#EXTINF:8.0,\nseg-2-v1-a1.m4s\n#EXT-X-ENDLIST\n")
        }

        server.createContext("/orphan/seg-5-v1-a1.m4s") { exchange ->
            send(exchange, 200, "raw binary fmp4 bytes")
        }

        server.createContext("/page") { exchange ->
            send(exchange, 200, "<!DOCTYPE html><html><body>Video Page</body></html>")
        }

        server.createContext("/binary-stream") { exchange ->
            send(exchange, 200, "not a playlist binary payload")
        }

        server.createContext("/dash/manifest.mpd") { exchange ->
            send(exchange, 200, """<?xml version="1.0"?><MPD mediaPresentationDuration="PT2M30.5S"></MPD>""")
        }

        server.start()
    }

    @AfterEach
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun inspectDirectMediaPlaylistComputesDurationAndForwardsHeaders() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect(
            url = "$baseUrl/media.m3u8",
            referer = "https://player.example.com/",
            userAgent = "CustomAgent/1.0",
        )

        assertEquals("$baseUrl/media.m3u8", metadata.effectiveUrl)
        assertNull(metadata.selectedProgramIndex)
        assertTrue(metadata.isDirectMediaPlaylist)
        assertNotNull(metadata.totalDurationSeconds)
        assertEquals(10.0, metadata.totalDurationSeconds!!, 0.0001)
        assertEquals("https://player.example.com/", lastReferer)
        assertEquals("CustomAgent/1.0", lastUserAgent)
    }

    @Test
    fun inspectMuxedMasterPlaylistResolvesBestVariantAndDuration() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect("$baseUrl/master-muxed.m3u8")

        assertEquals("$baseUrl/variants/high.m3u8", metadata.effectiveUrl)
        assertNull(metadata.selectedProgramIndex)
        assertTrue(metadata.isDirectMediaPlaylist)
        assertEquals(22.5, metadata.totalDurationSeconds!!, 0.0001)
    }

    @Test
    fun inspectMasterWithExternalRenditionsKeepsMasterUrlAndSelectsProgram() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect("$baseUrl/master-renditions.m3u8")

        assertEquals("$baseUrl/master-renditions.m3u8", metadata.effectiveUrl)
        assertEquals(1, metadata.selectedProgramIndex)
        assertFalse(metadata.isDirectMediaPlaylist)
        assertEquals(22.5, metadata.totalDurationSeconds!!, 0.0001)
    }

    @Test
    fun inspectResolvesRelativeVariantsAgainstRedirectedUri() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect("$baseUrl/redirect-master")

        assertEquals("$baseUrl/nested/sub/playlist.m3u8", metadata.effectiveUrl)
        assertTrue(metadata.isDirectMediaPlaylist)
        assertEquals(7.0, metadata.totalDurationSeconds!!, 0.0001)
    }

    @Test
    fun inspectFallsBackGracefullyOnHttpErrorAndRecordsStatusCode() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect("$baseUrl/missing.m3u8")

        assertEquals("$baseUrl/missing.m3u8", metadata.effectiveUrl)
        assertNull(metadata.selectedProgramIndex)
        assertFalse(metadata.isDirectMediaPlaylist)
        assertNull(metadata.totalDurationSeconds)
        assertEquals(M3u8InspectionFailure.HTTP_ERROR, metadata.failureReason)
        assertEquals(404, metadata.httpStatusCode)
    }

    @Test
    fun inspectAutomaticallyResolvesHls4SegmentUrlToSiblingPlaylist() {
        val inspector = HttpM3u8PlaylistInspector()
        val metadata = inspector.inspect("$baseUrl/hls4/2160p.av1.mp4/seg-9-v1-a1.m4s")

        assertEquals("$baseUrl/hls4/2160p.av1.mp4/index-v1-a1.m3u8", metadata.effectiveUrl)
        assertTrue(metadata.isDirectMediaPlaylist)
        assertNull(metadata.failureReason)
        assertEquals(16.0, metadata.totalDurationSeconds!!, 0.0001)
    }

    @Test
    fun inspectRoutesNumberedOrphanSegmentToSegmentSequenceAndDetectsHtmlDashAndNonPlaylist() {
        val inspector = HttpM3u8PlaylistInspector()

        val orphanSegment = inspector.inspect("$baseUrl/orphan/seg-5-v1-a1.m4s")
        assertEquals(StreamSourceType.SEGMENT_SEQUENCE, orphanSegment.sourceType)
        assertNull(orphanSegment.failureReason)

        val dash = inspector.inspect("$baseUrl/dash/manifest.mpd")
        assertEquals(StreamSourceType.DASH_MANIFEST, dash.sourceType)
        assertNull(dash.failureReason)
        assertEquals(150.5, dash.totalDurationSeconds ?: return, 0.001)

        val htmlPage = inspector.inspect("$baseUrl/page")
        assertEquals(StreamSourceType.WEBPAGE_OR_GENERIC, htmlPage.sourceType)
        assertEquals(M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST, htmlPage.failureReason)

        val nonPlaylist = inspector.inspect("$baseUrl/binary-stream")
        assertEquals(StreamSourceType.WEBPAGE_OR_GENERIC, nonPlaylist.sourceType)
        assertEquals(M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST, nonPlaylist.failureReason)
    }

    private fun send(exchange: HttpExchange, status: Int, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/vnd.apple.mpegurl; charset=UTF-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
