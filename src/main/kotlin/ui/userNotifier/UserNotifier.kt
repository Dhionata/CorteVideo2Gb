package ui.userNotifier

import audio.adjust.AudioAdjustmentData
import data.streams.audio.AudioStream
import java.io.File

interface UserNotifier {
    fun showError(message: String)
    fun showWarning(message: String)
    fun showInfo(message: String)
    fun again(): Boolean
    fun option(): Int
    fun selectAudioStreams(
        audioStream1: List<AudioStream>,
        audioStream: List<AudioStream>,
        file1: File,
        file2: File,
    ): List<Pair<File, AudioStream>>

    fun smallFile(): Int
    fun noFreeSpace()
    fun codecSelection(availableCodecs: Array<String>): String
    fun adjustAudioStreams(
        audioStreams: List<AudioStream>,
    ): AudioAdjustmentData

    fun confirmation(string: String): Boolean
    fun expectedSize(): Double?
    fun whichExtension(original: String): String
    fun selectComparisonMethod(availableMethods: Array<String>): String
    fun selectVideoStream(file1: File, file2: File): File
}
