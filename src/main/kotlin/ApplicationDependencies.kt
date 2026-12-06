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
import dependencies.installer.ToolDownloader
import download.m3u8.*
import join.FfmpegJoin
import join.Join
import merge.AudioMerger
import merge.FfprobeAudioMerger
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import mp4.extension.ChangeExtension
import mp4.extension.ChangeExtensionDefault
import org.slf4j.LoggerFactory
import ui.fileSelector.DirectorySelector
import ui.fileSelector.JFileChooserDirectorySelector
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import video.combine.FfmpegVideoFlacCombiner
import video.combine.VideoFlacCombiner
import video.quality.QualityCalculator
import video.quality.QualityCalculatorDefault
import video.reencode.FfmpegFileRecoder
import video.reencode.FileRecoder
import video.reencode.hdr.converter.DolbyVisionConversionRunner
import video.reencode.hdr.detector.DefaultHdrDetector
import video.reencode.hdr.detector.HdrDetector
import video.reencode.hdr.strip.FfmpegRemoveDoviKeepHdr10Plus
import video.reencode.hdr.strip.RemoveDoviKeepHdr10Plus
import video.reencode.hdr.tenplus.DoviToHdr10
import video.reencode.hdr.tenplus.FfmpegDoviToHdr10
import video.reencode.hdr.tenplus.dynamic.DoviToHdr10PlusDynamic
import video.reencode.hdr.tenplus.dynamic.FfmpegDoviToHdr10PlusDynamic
import video.reencode.hdr.validation.HdrInputValidator
import video.subtitle.FfmpegVideoSubtitle
import video.subtitle.VideoSubtitle
import java.util.*

/**
 * A container for application dependencies, using lazy initialization to save memory and startup time.
 *
 * This class acts as a simple Dependency Injection (DI) container. Objects are created only when
 * they are first accessed. It wires together the various services and strategies used throughout
 * the application.
 *
 * @property userNotifier The service used for UI interactions.
 * @property commandRunner The service used for executing external commands.
 * @property fileUtilities The service used for file system operations.
 * @property timeCalculator The service used for time parsing and calculations.
 * @property messages The resource bundle containing localized strings.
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
        ToolDownloader()
    }

    val doviToHdr10: DoviToHdr10 by lazy {
        logger.info("Initializing DoviToHdr10.")
        FfmpegDoviToHdr10(
            commandRunner,
            toolDownloader,
            inputValidator = hdrInputValidator,
        )
    }
    private val hdrDetector: HdrDetector by lazy {
        logger.info("Initializing HdrDetector.")
        DefaultHdrDetector(streamsImplementations)
    }
    private val hdrInputValidator: HdrInputValidator by lazy {
        logger.info("Initializing HdrInputValidator.")
        HdrInputValidator(commandRunner)
    }
    val doviToHdr10PlusDynamic: DoviToHdr10PlusDynamic by lazy {
        logger.info("Initializing DoviToHdr10PlusDynamic.")
        FfmpegDoviToHdr10PlusDynamic(
            commandRunner,
            toolDownloader,
            inputValidator = hdrInputValidator,
        )
    }
    val removeDoviKeepHdr10Plus: RemoveDoviKeepHdr10Plus by lazy {
        logger.info("Initializing RemoveDoviKeepHdr10Plus.")
        FfmpegRemoveDoviKeepHdr10Plus(
            commandRunner,
            toolDownloader,
            inputValidator = hdrInputValidator,
        )
    }
    val doviConversionRunner: DolbyVisionConversionRunner by lazy {
        logger.info("Initializing DolbyVisionConversionRunner.")
        DolbyVisionConversionRunner(hdrDetector, fileUtilities, hdrInputValidator)
    }
    private val directorySelector: DirectorySelector by lazy {
        logger.info("Initializing DirectorySelector.")
        JFileChooserDirectorySelector(messages)
    }
    val m3u8DownloadInputProvider: M3u8DownloadInputProvider by lazy {
        logger.info("Initializing M3u8DownloadInputProvider.")
        SwingM3u8DownloadInputProvider(userNotifier, directorySelector, messages)
    }
    private val ytDlpExecutableProvider: YtDlpExecutableProvider by lazy {
        logger.info("Initializing YtDlpExecutableProvider.")
        DefaultYtDlpExecutableProvider(toolDownloader)
    }
    private val externalStreamDownloader: ExternalStreamDownloader by lazy {
        logger.info("Initializing YtDlpStreamDownloader.")
        YtDlpStreamDownloader(commandRunner, ytDlpExecutableProvider)
    }
    val m3u8Downloader: M3u8Downloader by lazy {
        logger.info("Initializing M3u8Downloader.")
        FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = fileUtilities,
            externalStreamDownloader = externalStreamDownloader,
        )
    }
}
