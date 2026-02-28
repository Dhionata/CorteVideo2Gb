package data.streams.video

import java.io.File

/**
 * Defines a contract for representing the properties of a single video stream.
 */
interface VideoStream {
    var originalFile: File?
    var index: String?
    var codec: String?
    var language: String?
    var title: String?
    var width: String?
    var height: String?
    var displayAspectRatio: String?
    var frameRate: String?
    var bitrate: String?
    var pixelFormat: String?
    var frameCount: String?
}
