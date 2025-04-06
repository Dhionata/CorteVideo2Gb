package data.streams.audio

import java.io.File

interface AudioStream {
    var index: String?
    var language: String?
    var codec: String?
    var sampleRate: String?
    var channels: String?
    var bitrate: String?
    var title: String?
    var originalSourceFile: File?
}
