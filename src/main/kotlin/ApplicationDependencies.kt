package dependencies

import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import cut.Cutter
import cut.FfmpegCutter
import data.MediaAnalyser
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.TimeCalculator
import java.util.*
import join.FfmpegJoin
import join.Join
import merge.AudioMerger
import merge.FfprobeAudioMerger
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import mp4.extension.ChangeExtension
import mp4.extension.ChangeExtensionDefault
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import video.combine.FfmpegVideoFlacCombiner
import video.combine.VideoFlacCombiner
import video.quality.QualityCalculator
import video.quality.QualityCalculatorDefault
import video.reencode.FfmpegFileRecoder
import video.reencode.FileRecoder
import video.subtitle.FfmpegVideoSubtitle
import video.subtitle.VideoSubtitle

/**
 * A container for application dependencies, using lazy initialization to save memory. Objects are
 * created only when they are first accessed.
 */
class ApplicationDependencies(
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val timeCalculator: TimeCalculator,
    private val messages: ResourceBundle,
) {
    private val logger = LoggerFactory.getLogger(ApplicationDependencies::class.java)

    private val streamsImplementations: Set<Streams> by lazy {
        logger.info("Initializing Streams implementations.")
        setOf(FfprobeStreams(commandRunner), MediainfoStreams(commandRunner))
    }
    val mediaAnalyser: MediaAnalyser by lazy {
        logger.info("Initializing MediaAnalyser.")
        MediaAnalyser(streamsImplementations)
    }
    val codecsProvider: CodecsProvider by lazy {
        logger.info("Initializing CodecsProvider.")
        FfmpegCodecsProvider(commandRunner)
    }
    private val audioStreamToFlac: AudioStreamToFlac by lazy {
        logger.info("Initializing AudioStreamToFlac.")
        FfmpegAudioStreamToFlac(fileUtilities, commandRunner)
    }
    private val videoFlacCombiner: VideoFlacCombiner by lazy {
        logger.info("Initializing VideoFlacCombiner.")
        FfmpegVideoFlacCombiner(
            commandRunner,
            fileUtilities,
            codecsProvider,
            userNotifier,
            audioStreamToFlac,
            timeCalculator
        )
    }
    val converterMp4: ConverterMp4 by lazy {
        logger.info("Initializing ConverterMp4.")
        FfmpegConverterMp4(
            commandRunner,
            audioStreamToFlac,
            videoFlacCombiner,
            fileUtilities,
            mediaAnalyser,
            timeCalculator
        )
    }
    val cutter: Cutter by lazy {
        logger.info("Initializing Cutter.")
        FfmpegCutter(timeCalculator, converterMp4, commandRunner, fileUtilities)
    }
    val audioMerger: AudioMerger by lazy {
        logger.info("Initializing AudioMerger.")
        FfprobeAudioMerger(
            streamsImplementations,
            audioStreamToFlac,
            userNotifier,
            commandRunner,
            fileUtilities,
            timeCalculator
        )
    }
    val join: Join by lazy {
        logger.info("Initializing Join.")
        FfmpegJoin(commandRunner, fileUtilities, codecsProvider, userNotifier)
    }
    val videoSubtitle: VideoSubtitle by lazy {
        logger.info("Initializing VideoSubtitle.")
        FfmpegVideoSubtitle(
            commandRunner,
            fileUtilities,
            codecsProvider,
            userNotifier,
            streamsImplementations,
            timeCalculator
        )
    }
    val audioAdjustment: AudioAdjustment by lazy {
        logger.info("Initializing AudioAdjustment.")
        FfmpegAudioAdjustment(userNotifier, commandRunner, fileUtilities, timeCalculator, messages)
    }
    val fileRecoder: FileRecoder by lazy {
        logger.info("Initializing FileRecoder.")
        FfmpegFileRecoder(
            codecsProvider,
            userNotifier,
            commandRunner,
            fileUtilities,
            timeCalculator
        )
    }
    val changeExtension: ChangeExtension by lazy {
        logger.info("Initializing ChangeExtension.")
        ChangeExtensionDefault()
    }
    val qualityCalculator: QualityCalculator by lazy {
        logger.info("Initializing QualityCalculator.")
        QualityCalculatorDefault(commandRunner, userNotifier, mediaAnalyser, timeCalculator)
    }
    private val toolDownloader by lazy {
        logger.info("Initializing ToolDownloader.")
        dependencies.installer.ToolDownloader()
    }

    val doviToHdr10Plus: video.reencode.hdr.DoviToHdr10Plus by lazy {
        logger.info("Initializing DoviToHdr10Plus.")
        video.reencode.hdr.FfmpegDoviToHdr10Plus(commandRunner, toolDownloader)
    }
    val hdrDetector: video.reencode.hdr.HdrDetector by lazy {
        logger.info("Initializing HdrDetector.")
        video.reencode.hdr.DefaultHdrDetector(streamsImplementations)
    }
    val doviToHdr10PlusDynamic: video.reencode.hdr.DoviToHdr10PlusDynamic by lazy {
        logger.info("Initializing DoviToHdr10PlusDynamic.")
        video.reencode.hdr.FfmpegDoviToHdr10PlusDynamic(
            commandRunner,
            toolDownloader,
            mediaAnalyser
        )
    }
}
