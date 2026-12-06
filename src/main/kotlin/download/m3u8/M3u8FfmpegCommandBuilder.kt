package download.m3u8

import java.io.File

/**
 * Builds FFmpeg command arrays for strictly lossless (`-c copy`) HLS, MPEG-DASH, and local remux operations.
 *
 * Never emits any video, audio, or subtitle encoder or transcoding filter flags.
 */
class M3u8FfmpegCommandBuilder {
    companion object {
        private const val PROTOCOL_WHITELIST = "http,https,tcp,tls,crypto,data,httpproxy"
    }

    /**
     * Constructs the FFmpeg command array for downloading [metadata] (HLS or DASH) into [outputFile].
     */
    fun build(
        metadata: M3u8PlaylistMetadata,
        outputFile: File,
        outputFormat: M3u8OutputFormat,
        referer: String? = null,
        userAgent: String? = null,
    ): Array<String> {
        val isDash = metadata.sourceType == StreamSourceType.DASH_MANIFEST

        val command = mutableListOf(
            "ffmpeg",
            "-hide_banner",
            "-y",
            "-protocol_whitelist", PROTOCOL_WHITELIST,
            "-allowed_extensions", "ALL",
        )

        if (!isDash) {
            command.addAll(
                listOf(
                    "-http_persistent", "1",
                    "-http_multiple", "1",
                    "-seg_max_retry", "5",
                )
            )
        }

        command.addAll(
            listOf(
                "-reconnect", "1",
                "-reconnect_streamed", "1",
                "-reconnect_on_network_error", "1",
                "-reconnect_delay_max", "5",
            )
        )

        if (!userAgent.isNullOrBlank()) {
            command.addAll(listOf("-user_agent", userAgent))
        }
        if (!referer.isNullOrBlank()) {
            command.addAll(listOf("-referer", referer))
        }

        command.addAll(listOf("-f", if (isDash) "dash" else "hls", "-i", metadata.effectiveUrl))

        val programIndex = metadata.selectedProgramIndex
        if (programIndex != null) {
            command.addAll(listOf("-map", "0:p:$programIndex:v?", "-map", "0:p:$programIndex:a?"))
            if (outputFormat != M3u8OutputFormat.MP4) {
                command.addAll(listOf("-map", "0:p:$programIndex:s?"))
            }
        } else if (metadata.isDirectMediaPlaylist) {
            command.addAll(listOf("-map", "0:v?", "-map", "0:a?"))
            if (outputFormat != M3u8OutputFormat.MP4) {
                command.addAll(listOf("-map", "0:s?"))
            }
        }

        command.addAll(listOf("-c", "copy"))

        if (outputFormat == M3u8OutputFormat.MP4) {
            command.addAll(listOf("-movflags", "+faststart"))
        }

        command.add(outputFile.path)
        return command.toTypedArray()
    }

    /**
     * Builds a strictly lossless (`-c copy`) local remux command for reconstructed segment sequences.
     */
    fun buildRemuxCommand(
        inputFile: File,
        outputFile: File,
        outputFormat: M3u8OutputFormat,
    ): Array<String> {
        val command = mutableListOf(
            "ffmpeg",
            "-hide_banner",
            "-y",
            "-i", inputFile.path,
            "-map", "0:v?",
            "-map", "0:a?",
        )

        if (outputFormat != M3u8OutputFormat.MP4) {
            command.addAll(listOf("-map", "0:s?"))
        }

        command.addAll(listOf("-c", "copy"))

        if (outputFormat == M3u8OutputFormat.MP4) {
            command.addAll(listOf("-movflags", "+faststart"))
        }

        command.add(outputFile.path)
        return command.toTypedArray()
    }
}
