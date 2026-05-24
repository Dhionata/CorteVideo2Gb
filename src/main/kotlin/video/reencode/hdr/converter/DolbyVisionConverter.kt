package video.reencode.hdr.converter

import java.io.File
import java.util.*
import ui.userNotifier.UserNotifier

/**
 * Defines a common contract for converting Dolby Vision metadata to HDR10+.
 */
interface DolbyVisionConverter {
    /**
     * Verifies and downloads necessary external tools.
     *
     * @param userNotifier The service to report errors or progress.
     */
    fun verifyDependencies(userNotifier: UserNotifier)

    /**
     * Executes the conversion pipeline.
     *
     * @param videoFile The source video file containing Dolby Vision.
     * @param userNotifier Service to update the user on progress.
     * @param messages Resource bundle for localized user messages.
     */
    fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}
