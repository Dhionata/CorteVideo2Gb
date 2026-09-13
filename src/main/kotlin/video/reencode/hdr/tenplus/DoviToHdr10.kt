package video.reencode.hdr.tenplus

import ui.userNotifier.UserNotifier
import video.reencode.hdr.converter.DolbyVisionConverter
import java.io.File
import java.util.*

/** Converts a Dolby Vision HEVC base layer into plain HDR10 by removing DoVi metadata. */
interface DoviToHdr10 : DolbyVisionConverter {
    override fun verifyDependencies(userNotifier: UserNotifier)

    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}
