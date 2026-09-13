package video.reencode.hdr.converter

import ui.userNotifier.UserNotifier
import video.reencode.hdr.HdrOperation
import java.io.File
import java.util.*

/**
 * Defines a common contract for converting Dolby Vision metadata to HDR10+.
 */
interface DolbyVisionConverter {
    /** Describes the output semantics shown to the user and used by shared validation. */
    val operation: HdrOperation
        get() = HdrOperation.TO_HDR10

    /**
     * The multiplier for the output directory space requirements based on the input file size.
     */
    val outputSpaceMultiplier: Double

    /**
     * The multiplier for the system temporary directory space requirements based on the input file size.
     */
    val tempSpaceMultiplier: Double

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
