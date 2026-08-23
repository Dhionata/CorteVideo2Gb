package video.reencode.hdr.strip

import ui.userNotifier.UserNotifier
import video.reencode.hdr.converter.DolbyVisionConverter
import java.io.File
import java.util.*

/**
 * Defines a contract for removing Dolby Vision metadata from hybrid MKVs
 * while keeping dynamic HDR10+ and base HDR10 color information.
 */
interface RemoveDoviKeepHdr10Plus : DolbyVisionConverter {
    /**
     * Verifies and downloads/checks necessary external tools (like `dovi_tool`, `hdr10plus_tool` and `mkvmerge`).
     *
     * @param userNotifier The service to report errors or progress.
     */
    override fun verifyDependencies(userNotifier: UserNotifier)

    /**
     * Executes the Dolby Vision removal and HDR10+ preservation pipeline.
     *
     * @param videoFile The source video file containing Dolby Vision and HDR10+ metadata.
     * @param userNotifier Service to update the user on progress.
     * @param messages Resource bundle for localized user messages.
     */
    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}
