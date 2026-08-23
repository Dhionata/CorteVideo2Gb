package support

import audio.adjust.AudioAdjustmentData
import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.subtitle.SubtitleStream
import data.streams.video.VideoStream
import ui.userNotifier.UserNotifier
import java.io.File

class RecordingCommandRunner(
    private val exitCode: Int = 0,
    private val output: String = "",
) : CommandRunner {
    val commands: MutableList<List<String>> = mutableListOf<List<String>>()

    override fun runCommand(
        command: Array<String>,
        workingDirectory: File?,
        totalDuration: Double?,
        totalFrames: Long?,
    ): Pair<Int, String> {
        commands += command.toList()
        return Pair(exitCode, output)
    }
}

class StaticStreams(
    private val info: List<Map<String, String>>,
    override val supportedAudioCodecs: Set<String> =
        setOf(
            "aac",
            "mp3",
            "ac3",
            "eac3",
            "alac",
            "opus",
            "mp2",
            "pcm_s16le",
            "pcm_s24le",
            "amr_nb",
            "amr_wb",
            "flac",
            "dts"
        ),
) : Streams {
    override fun getStreamsInfo(file: File): List<Map<String, String>> = info

    override fun getAudioStreams(file: File): List<AudioStream> = emptyList()

    override fun getUnsupportedAudioStreams(file: File): List<AudioStream> = emptyList()

    override fun getVideoStreams(file: File): List<VideoStream> = emptyList<VideoStream>()

    override fun getSubtitleStreams(file: File): List<SubtitleStream> = emptyList<SubtitleStream>()
}

open class FakeUserNotifier : UserNotifier {
    var selectedCodec: String = "libx264"
    private var selectedComparisonMethod: String = "Fake"
    var selectedVideoFile: File? = null
    var selectedAudioStreams: List<Pair<File, AudioStream>> = emptyList()
    private var confirmationResponse: Boolean = true
    private var expectedSizeResponse: Double? = null
    var desiredExtensionResponse: String = "mp4"
    val infoMessages = mutableListOf<String>()
    val warningMessages = mutableListOf<String>()
    val errorMessages = mutableListOf<String>()

    override fun showError(message: String) {
        errorMessages += message
    }

    override fun showWarning(message: String) {
        warningMessages += message
    }

    override fun showInfo(message: String) {
        infoMessages += message
    }

    override fun again(): Boolean = false

    override fun option(): Int = 0

    override fun selectAudioStreams(
        audioStreams1: List<AudioStream>,
        audioStreams2: List<AudioStream>,
        file1: File,
        file2: File,
    ): List<Pair<File, AudioStream>> = selectedAudioStreams

    override fun smallFile(): Int = 1

    override fun noFreeSpace() {
        warningMessages += "no-free-space"
    }

    override fun codecSelection(availableCodecs: Array<String>): String = selectedCodec

    override fun adjustAudioStreams(audioStreams: List<AudioStream>): AudioAdjustmentData {
        return AudioAdjustmentData(audioStreams, 1.0, isAdvance = false)
    }

    override fun confirmation(message: String): Boolean = confirmationResponse

    override fun expectedSize(): Double? = expectedSizeResponse

    override fun whichExtension(original: String): String = desiredExtensionResponse

    override fun selectComparisonMethod(availableMethods: Array<String>): String =
        selectedComparisonMethod

    override fun selectVideoStream(file1: File, file2: File): File = selectedVideoFile ?: file1
}

class FakeAudioStreamToFlac : AudioStreamToFlac {
    override fun convertToFlac(
        streamsToConvert: List<AudioStream>,
        originalFile: File,
    ): Map<String, File> = emptyMap()

    override fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
    ): File? = null

    override fun mapAudioStreams(
        allAudioStreams: List<AudioStream>,
        flacFiles: Map<String, File>,
        commandList: MutableList<String>,
    ): Unit = Unit
}
