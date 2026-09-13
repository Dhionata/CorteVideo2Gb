package video.reencode.hdr.strip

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

/** Removes DoVi while preserving an already present HDR10+ metadata stream. */
class FfmpegRemoveDoviKeepHdr10Plus(
    commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
    private val inputValidator: HdrInputValidator = HdrInputValidator(commandRunner),
    private val hevcExtractor: HdrHevcExtractor = HdrHevcExtractor(commandRunner),
    private val rpuExtractor: DoviRpuExtractor = DoviRpuExtractor(commandRunner),
    private val containerRemuxer: HdrContainerRemuxer = HdrContainerRemuxer(commandRunner),
) : RemoveDoviKeepHdr10Plus {
    override val operation: HdrOperation = HdrOperation.KEEP_HDR10_PLUS
    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 3.0

    private val commandExecutor = HdrCommandExecutor(commandRunner)
    private val logger = LoggerFactory.getLogger(FfmpegRemoveDoviKeepHdr10Plus::class.java)
    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        doviToolExe = toolDownloader.ensureDoviToolIsDownloaded()
        hdr10PlusToolExe = toolDownloader.ensureHdr10PlusToolIsDownloaded()
    }

    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle) {
        val inputInfo = inputValidator.validate(videoFile, operation)
        val doviTool = doviToolExe
            ?: throw IllegalStateException("A ferramenta dovi_tool não foi inicializada.")
        val hdr10PlusTool = hdr10PlusToolExe
            ?: throw IllegalStateException("A ferramenta hdr10plus_tool não foi inicializada.")
        val tempDir = HdrTempDirectory.create("temp_dovi_hybrid_")
        val desiredOutput = HdrOutputNaming.desiredOutput(videoFile, operation)
        val tempRemux = File(tempDir, "remuxed.${videoFile.extension}")

        try {
            val sourceHevc = File(tempDir, "source.hevc")
            val rpu = File(tempDir, "rpu.bin")
            val hdr10PlusJson = File(tempDir, "existing_hdr10plus.json")
            val cleanHevc = File(tempDir, "clean_hdr10plus.hevc")
            val injectedHevc = File(tempDir, "injected_hdr10plus.hevc")

            hevcExtractor.extract(videoFile, sourceHevc)
            rpuExtractor.extract(doviTool, sourceHevc, rpu)
            rpu.delete()
            commandExecutor.run(
                listOf(
                    hdr10PlusTool.absolutePath,
                    "extract",
                    "-i",
                    sourceHevc.absolutePath,
                    "-o",
                    hdr10PlusJson.absolutePath,
                )
            )
            requireValidFile(hdr10PlusJson, "extração do HDR10+")

            // Drop existing HDR10+ before injecting the saved JSON, avoiding duplicate metadata.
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

            commandExecutor.run(
                listOf(
                    hdr10PlusTool.absolutePath,
                    "inject",
                    "-i",
                    cleanHevc.absolutePath,
                    "-j",
                    hdr10PlusJson.absolutePath,
                    "-o",
                    injectedHevc.absolutePath,
                )
            )
            requireValidFile(injectedHevc, "reinjeção HDR10+")
            cleanHevc.delete()

            containerRemuxer.remux(videoFile, injectedHevc, inputInfo, tempRemux)
            val finalOutput = OutputPathResolver.moveAtomicallyWithoutOverwrite(tempRemux, desiredOutput)
            logger.info("Hybrid HDR10+ output published at {}", finalOutput.absolutePath)
            userNotifier.showInfo(messages.getString("dovi_removido_hdr10plus_preservado_sucesso"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun requireValidFile(file: File, operation: String) {
        check(file.isFile && file.length() > 0L) {
            "A $operation não gerou um arquivo válido."
        }
    }
}
