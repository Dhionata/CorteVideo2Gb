package video.reencode.hdr.tenplus

import ui.userNotifier.UserNotifier
import video.reencode.hdr.converter.DolbyVisionConverter
import java.io.File
import java.util.*

/**
 * Defines a contract for components responsible for converting a Dolby Vision video
 * into a standard HDR10+ format by stripping proprietary DoVi metadata.
 */
interface DoviToHdr10Plus : DolbyVisionConverter {
    /**
     * Verifies and downloads any necessary external tools (like `dovi_tool`) required for the conversion.
     *
     * @param userNotifier The service to report errors or progress during tool verification.
     */
    override fun verifyDependencies(userNotifier: UserNotifier)

    /**
     * Executes the conversion from Dolby Vision to HDR10+.
     *
     * @param videoFile The source video file containing Dolby Vision metadata.
     * @param userNotifier Service to update the user on the progress.
     * @param messages Resource bundle for localized user messages.
     */
    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}
