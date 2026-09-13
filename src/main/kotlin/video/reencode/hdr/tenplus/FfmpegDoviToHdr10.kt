package video.reencode.hdr.tenplus

import data.command.CommandRunner
import data.fileUtilities.OutputPathResolver
import dependencies.installer.ToolDownloader
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.reencode.hdr.HdrOperation
import video.reencode.hdr.pipeline.*
import video.reencode.hdr.validation.HdrInputValidator
import java.io.File
import java.util.*

/** File-based DoVi to HDR10 conversion with explicit stream mapping and atomic publication. */
class FfmpegDoviToHdr10(
    commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
    private val inputValidator: HdrInputValidator = HdrInputValidator(commandRunner),
    private val hevcExtractor: HdrHevcExtractor = HdrHevcExtractor(commandRunner),
    private val rpuExtractor: DoviRpuExtractor = DoviRpuExtractor(commandRunner),
    private val containerRemuxer: HdrContainerRemuxer = HdrContainerRemuxer(commandRunner),
) : DoviToHdr10 {
    override val operation: HdrOperation = HdrOperation.TO_HDR10
    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 2.5

    private val commandExecutor = HdrCommandExecutor(commandRunner)
    private val logger = LoggerFactory.getLogger(FfmpegDoviToHdr10::class.java)
    private var doviToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        doviToolExe = toolDownloader.ensureDoviToolIsDownloaded()
    }

    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle) {
        val inputInfo = inputValidator.validate(videoFile, operation)
        val doviTool = doviToolExe
            ?: throw IllegalStateException("A ferramenta dovi_tool não foi inicializada.")
        val tempDir = HdrTempDirectory.create("temp_dovi_hdr10_")
        val desiredOutput = HdrOutputNaming.desiredOutput(videoFile, operation)
        val tempRemux = File(tempDir, "remuxed.${videoFile.extension}")

        try {
            val sourceHevc = File(tempDir, "source.hevc")
            val rpu = File(tempDir, "rpu.bin")
            val cleanHevc = File(tempDir, "clean_hdr10.hevc")

            hevcExtractor.extract(videoFile, sourceHevc)
            rpuExtractor.extract(doviTool, sourceHevc, rpu)
            rpu.delete()
            commandExecutor.run(
                listOf(
                    doviTool.absolutePath,
                    "--drop-hdr10plus",
                    "remove",
                    "-i",
                    sourceHevc.absolutePath,
                    "-o",
                    cleanHevc.absolutePath,
                )
            )
            requireValidFile(cleanHevc, "remoção do Dolby Vision")
            sourceHevc.delete()

            containerRemuxer.remux(videoFile, cleanHevc, inputInfo, tempRemux)
            val finalOutput = OutputPathResolver.moveAtomicallyWithoutOverwrite(tempRemux, desiredOutput)
            logger.info("DoVi removed and HDR10 output published at {}", finalOutput.absolutePath)
            userNotifier.showInfo(messages.getString("dovi_convertido_sucesso"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun requireValidFile(file: File, operation: String) {
        check(file.isFile && file.length() > 0L) {
            "A $operation não gerou um fluxo HEVC válido."
        }
    }
}
