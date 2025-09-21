package data.streams.file

import java.io.File

/**
 * Defines a contract for representing the general properties of a media file container.
 */
interface MediaFile {
    var originalFile: File?
    var formatName: String?
    var duration: String?
    var fileSize: String?
    var bitrate: String?
    var title: String?
    var encoder: String?
}
