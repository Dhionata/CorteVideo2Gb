package video.reencode.hdr.tenplus.dynamic

import ui.userNotifier.UserNotifier
import video.reencode.hdr.converter.DolbyVisionConverter
import java.io.File
import java.util.*

/**
 * Converts Dolby Vision dynamic metadata to HDR10+ dynamic metadata using the full pipeline:
 * 1. ffmpeg: Extract HEVC from MKV
 * 2. dovi_tool extract-rpu: Extract RPU binary
 * 3. dovi_tool export: Export RPU as JSON
 * 4. DoviRpuToHdr10PlusConverter: Convert DoVi JSON → HDR10+ JSON (custom Kotlin code)
 * 5. hdr10plus_tool inject: Inject HDR10+ metadata into HEVC stream
 * 6. ffmpeg: Remux with original audio/subtitles
 */

/**
 * Defines a contract for converting Dolby Vision dynamic metadata (RPU) into
 * HDR10+ dynamic metadata, preserving scene-by-scene tone mapping instructions.
 */
interface DoviToHdr10PlusDynamic : DolbyVisionConverter {
    /**
     * Verifies and downloads necessary external tools (like `dovi_tool` and `hdr10plus_tool`).
     *
     * @param userNotifier The service to report errors or progress.
     */
    override fun verifyDependencies(userNotifier: UserNotifier)

    /**
     * Executes the full dynamic metadata conversion pipeline.
     *
     * @param videoFile The source video file containing Dolby Vision profile 7 or 8.1.
     * @param userNotifier Service to update the user on progress.
     * @param messages Resource bundle for localized user messages.
     */
    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}
