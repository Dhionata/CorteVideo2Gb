package video.reencode.hdr.tenplus.dynamic

import data.command.CommandRunner
import data.fileUtilities.OutputPathResolver
import dependencies.installer.ToolDownloader
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.reencode.hdr.HdrOperation
import video.reencode.hdr.pipeline.*
import video.reencode.hdr.tenplus.DoviRpuToHdr10PlusConverter
import video.reencode.hdr.validation.HdrInputValidator
import java.io.File
import java.util.*
import kotlin.math.abs

/** Converts DoVi RPU metadata into validated, approximate HDR10+ Dynamic metadata. */
class FfmpegDoviToHdr10PlusDynamic(
    commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
    private val converter: DoviRpuToHdr10PlusConverter = DoviRpuToHdr10PlusConverter(),
    private val inputValidator: HdrInputValidator = HdrInputValidator(commandRunner),
    private val hevcExtractor: HdrHevcExtractor = HdrHevcExtractor(commandRunner),
    private val containerRemuxer: HdrContainerRemuxer = HdrContainerRemuxer(commandRunner),
    private val rpuExtractor: DoviRpuExtractor = DoviRpuExtractor(commandRunner),
) : DoviToHdr10PlusDynamic {
    override val operation: HdrOperation = HdrOperation.TO_HDR10_PLUS_DYNAMIC
    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 4.0

    private val commandExecutor = HdrCommandExecutor(commandRunner)
    private val logger = LoggerFactory.getLogger(FfmpegDoviToHdr10PlusDynamic::class.java)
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
        val tempDir = HdrTempDirectory.create("temp_dovi_dyn_")
        val desiredOutput = HdrOutputNaming.desiredOutput(videoFile, operation)
        val tempRemux = File(tempDir, "remuxed.${videoFile.extension}")

        try {
            val sourceHevc = File(tempDir, "source.hevc")
            val extractedRpu = File(tempDir, "RPU.bin")
            val rpuJson = File(tempDir, "RPU_export.json")
            val hdr10PlusJson = File(tempDir, "hdr10plus_metadata.json")
            val cleanHevc = File(tempDir, "clean_hdr10plus.hevc")
            val injectedHevc = File(tempDir, "injected_hdr10plus.hevc")

            hevcExtractor.extract(videoFile, sourceHevc)

            rpuExtractor.extract(doviTool, sourceHevc, extractedRpu)

            commandExecutor.run(
                listOf(
                    doviTool.absolutePath,
                    "export",
                    "-i",
                    extractedRpu.absolutePath,
                    "-d",
                    "all=${rpuJson.absolutePath}",
                )
            )
            requireValidFile(rpuJson, "exportação do RPU para JSON")

            val framesConverted = converter.convert(rpuJson, hdr10PlusJson)
            check(framesConverted > 0) {
                "Nenhum frame com metadados HDR foi convertido."
            }

            val expectedFrames = inputInfo.frameCount
            if (expectedFrames != null && expectedFrames > 0L) {
                val diff = abs(framesConverted.toLong() - expectedFrames)
                if (diff > 5 && diff.toDouble() / expectedFrames > 0.02) {
                    throw IllegalStateException(
                        "A metadata HDR10+ contém $framesConverted frames, mas o vídeo possui aproximadamente $expectedFrames frames. " +
                                "A operação foi cancelada para evitar dessincronização."
                    )
                }
            }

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
            requireValidFile(injectedHevc, "injeção HDR10+")
            cleanHevc.delete()

            containerRemuxer.remux(videoFile, injectedHevc, inputInfo, tempRemux)
            val finalOutput = OutputPathResolver.moveAtomicallyWithoutOverwrite(tempRemux, desiredOutput)
            logger.info("Dynamic HDR10+ output published at {}", finalOutput.absolutePath)
            userNotifier.showInfo(messages.getString("dovi_convertido_dinamico_sucesso"))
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
