package ui

import audio.adjust.AudioAdjustmentData
import java.io.File

interface UserNotifier {
    fun showError(message: String)
    fun showWarning(message: String)
    fun showInfo(message: String)
    fun again(): Boolean
    fun option(): Int
    fun selectAudioStreams(
        audioStreams1: List<Map<String, String>>,
        audioStreams2: List<Map<String, String>>,
        file1: File,
        file2: File,
    ): List<Pair<File, Map<String, String>>>

    fun smallFile(): Int
    fun noFreeSpace()
    fun codecSelection(availableCodecs: Array<String>): String
    fun adjustAudioStreams(
        audioStreams: List<Map<String, String>>,
    ): AudioAdjustmentData?

    fun confirmation(string: String): Boolean
    fun expectedSize(): Double?
    fun whichExtension(original: String): String
    fun selectComparisonMethod(availableMethods: Array<String>): String
    fun selectVideoStream(file1: File, file2: File): File
}
