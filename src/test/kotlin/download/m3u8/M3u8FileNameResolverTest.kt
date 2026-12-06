package download.m3u8

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

class M3u8FileNameResolverTest {
    private val resolver = M3u8FileNameResolver()
    private val outputDir = File("C:/videos")

    @Test
    fun resolvesCustomFileNameForSingleAndMultipleUrls() {
        val single = resolver.resolveDesiredFile(
            url = "https://cdn.example.com/a/index.m3u8",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.MP4,
            customFileName = "Meu Video: Parte 1.mp4",
        )
        assertEquals("Meu_Video_Parte_1.mp4", single.name)

        val second = resolver.resolveDesiredFile(
            url = "https://cdn.example.com/b/index.m3u8",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.MKV,
            customFileName = "Episodio",
            index = 1,
            totalUrls = 3,
        )
        assertEquals("Episodio_2.mkv", second.name)
    }

    @Test
    fun derivesMeaningfulParentNameWhenPlaylistNameIsGeneric() {
        val resolved = resolver.resolveDesiredFile(
            url = "https://cdn.example.com/shows/meu%20filme%202026/master.m3u8?token=abc",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.MP4,
        )

        assertEquals("meu_filme_2026.mp4", resolved.name)
    }

    @Test
    fun guardsWindowsReservedNamesAndProvidesFallback() {
        val reserved = resolver.resolveDesiredFile(
            url = "https://cdn.example.com/CON.m3u8",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.TS,
        )
        assertEquals("_CON.ts", reserved.name)

        val fallback = resolver.resolveDesiredFile(
            url = "https://cdn.example.com/",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.MKV,
        )
        assertEquals("m3u8_download.mkv", fallback.name)
    }

    @Test
    fun avoidsDoubleExtensionAndGenericSegmentNameForHls4SegmentUrls() {
        val resolved = resolver.resolveDesiredFile(
            url = "https://video-am.xhcdn.com/token/media=hls4/029/268/656/2160p.av1.mp4/seg-9-v1-a1.m4s",
            outputDirectory = outputDir,
            outputFormat = M3u8OutputFormat.MP4,
        )

        assertEquals("2160p.av1.mp4", resolved.name)
    }
}
