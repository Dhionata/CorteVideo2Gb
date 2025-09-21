package data.streams.subtitle

import java.io.File

/**
 * Defines a contract for representing the properties of a single subtitle stream.
 */
interface SubtitleStream {
    var originalFile: File?
    var index: String?
    var codec: String?
    var language: String?
    var title: String?

    /** A computed property to quickly identify if the subtitle is text-based. */
    val isTextBased: Boolean
}
