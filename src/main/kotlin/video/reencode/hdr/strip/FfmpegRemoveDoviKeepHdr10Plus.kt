package video.reencode.hdr.strip

import data.command.CommandRunner
import data.fileUtilities.OutputPathResolver
import dependencies.installer.ToolDownloader
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.reencode.hdr.AbstractDoviPipelineRunner
import java.io.File
import java.util.*

/**
 * FFmpeg, dovi_tool, hdr10plus_tool and mkvmerge-based implementation of [RemoveDoviKeepHdr10Plus].
 *
 * It extracts the HDR10+ dynamic metadata, strips the Dolby Vision layer (RPU)
 * entirely from the video stream using dovi_tool, reinjects the extracted HDR10+
 * metadata back into the clean stream, and remuxes it with original audio/subtitles
 * using mkvmerge to avoid leaving ghost DV configuration flags in the container.
 *
 * @property commandRunner Service for executing standalone commands.
 * @property toolDownloader Service to ensure external binaries are present.
 */
class FfmpegRemoveDoviKeepHdr10Plus(
    private val commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
) : AbstractDoviPipelineRunner(), RemoveDoviKeepHdr10Plus {

    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 2.0

    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegRemoveDoviKeepHdr10Plus::class.java)
    }

    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null
    private var mkvmergePath: String = "mkvmerge"

    override fun verifyDependencies(userNotifier: UserNotifier) {
        val (first, second) = toolDownloader.ensureToolsAreDownloaded()
        doviToolExe = first
        hdr10PlusToolExe = second
        findOrInstallMkvmerge(userNotifier)
    }

    private fun findOrInstallMkvmerge(userNotifier: UserNotifier) {
        val messages = ResourceBundle.getBundle("messages")

        // 1. Try path / system execution
        if (checkMkvmergeExecutable("mkvmerge")) {
            mkvmergePath = "mkvmerge"
            return
        }

        // 2. Try default Windows installation paths
        val defaultPaths = listOf(
            "C:\\Program Files\\MKVToolNix\\mkvmerge.exe",
            "C:\\Program Files (x86)\\MKVToolNix\\mkvmerge.exe"
        )
        for (path in defaultPaths) {
            if (File(path).exists() && checkMkvmergeExecutable(path)) {
                mkvmergePath = path
                logger.info("Found mkvmerge at default path: $path")
                return
            }
        }

        // 3. Prompt user to install
        val shouldInstallText = java.text.MessageFormat.format(
            messages.getString("nao_instalado_deseja_instalar"),
            "MKVToolNix"
        )
        val shouldInstall = userNotifier.confirmation(shouldInstallText)
        if (shouldInstall) {
            logger.info("Installing MKVToolNix...")
            val installCommand = arrayOf(
                "winget", "install", "--id", "MoritzBunkus.MKVToolNix",
                "--exact", "--source", "winget", "--accept-source-agreements",
                "--disable-interactivity", "--silent", "--accept-package-agreements", "--force"
            )
            val (exitCode, _) = commandRunner.runCommand(installCommand)
            if (exitCode != 0) {
                val manualInstallText = java.text.MessageFormat.format(
                    messages.getString("instale_manualmente"),
                    "MKVToolNix"
                )
                throw IllegalStateException(manualInstallText)
            }

            logger.info("Installation of MKVToolNix completed successfully, checking paths again...")

            // Check paths again after install
            for (path in defaultPaths) {
                if (File(path).exists() && checkMkvmergeExecutable(path)) {
                    mkvmergePath = path
                    logger.info("Found mkvmerge after install at path: $path")
                    val successText = java.text.MessageFormat.format(
                        messages.getString("dependencia_instalada_sucesso"),
                        "MKVToolNix"
                    )
                    userNotifier.showInfo(successText)
                    return
                }
            }

            // If still not found, throw exception
            val restartRequiredText = java.text.MessageFormat.format(
                messages.getString("dependencia_instalada_reinicie"),
                "MKVToolNix"
            )
            throw IllegalStateException(restartRequiredText)
        } else {
            val neededToExecutionText = java.text.MessageFormat.format(
                messages.getString("necessario_execusao"),
                "MKVToolNix"
            )
            throw IllegalStateException(neededToExecutionText)
        }
    }

    private fun checkMkvmergeExecutable(path: String): Boolean {
        return try {
            val (exitCode) = commandRunner.runCommand(arrayOf(path, "--version"))
            exitCode == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle) {
        val uniqueProcessId = UUID.randomUUID().toString()
        val tempDir = File(System.getProperty("java.io.tmpdir"), "temp_dovi_strip_$uniqueProcessId")

        if (!tempDir.exists() && !tempDir.mkdirs()) {
            throw IllegalStateException("Failed to create temporary directory for processing.")
        }

        try {
            val baseName = videoFile.nameWithoutExtension
            val hdr10PlusJsonFile = File(tempDir, "hdr10plus_metadata.json")
            val tempInjectedHevcFile = File(tempDir, "video_hdr10plus.hevc")
            val desiredOutputFile = File(
                videoFile.parentFile,
                "${baseName}_Pure_HDR10Plus.${videoFile.extension}"
            )
            val tempRemuxFile = File(
                tempDir,
                "remuxed.${videoFile.extension.ifBlank { "mkv" }}"
            )

            if (doviToolExe == null || hdr10PlusToolExe == null) {
                logger.warn("External tools not available. Aborting conversion.")
                userNotifier.showError(
                    "As ferramentas necessárias (dovi_tool, hdr10plus_tool) não foram encontradas. Conversão cancelada."
                )
                return
            }

            val doviToolPath = (doviToolExe ?: return).absolutePath
            val hdr10PlusToolPath = (hdr10PlusToolExe ?: return).absolutePath

            // ── Step 1: Extract original HDR10+ metadata to JSON ─────────────
            logger.info("Extracting HDR10+ metadata from: ${videoFile.name}")
            val baseExtractCmd = buildBaseExtractCmd(videoFile)
            val extractCmd = listOf(
                hdr10PlusToolPath,
                "extract",
                "-i", "-",
                "-o", hdr10PlusJsonFile.absolutePath
            )
            try {
                runPipeline(listOf(baseExtractCmd, extractCmd))
            } catch (e: Exception) {
                logger.warn("Failed to extract HDR10+ metadata.", e)
                userNotifier.showError(
                    "Não foi possível extrair os metadados HDR10+. O arquivo pode não ser um MKV híbrido contendo HDR10+."
                )
                return
            }

            if (!hdr10PlusJsonFile.exists() || hdr10PlusJsonFile.length() == 0L) {
                userNotifier.showError(
                    "Os metadados HDR10+ extraídos estão vazios ou inválidos."
                )
                return
            }

            // ── Step 2: Strip Dolby Vision layers to temporary HEVC stream ──────────
            val tempBLFile = File(tempDir, "temp_bl.hevc")
            logger.info("Stripping Dolby Vision layers to temporary HEVC stream...")
            val doviRemoveCmd = listOf(doviToolPath, "remove", "-i", "-", "-o", tempBLFile.absolutePath)

            runPipeline(listOf(baseExtractCmd, doviRemoveCmd))

            if (!tempBLFile.exists() || tempBLFile.length() == 0L) {
                throw RuntimeException("Failed to generate the stripped HEVC stream.")
            }

            // ── Step 3: Inject HDR10+ metadata to temporary injected HEVC file ──────────
            logger.info("Injecting HDR10+ metadata into temporary HEVC stream...")
            val injectCmd = arrayOf(
                hdr10PlusToolPath,
                "inject",
                "-i", tempBLFile.absolutePath,
                "-j", hdr10PlusJsonFile.absolutePath,
                "-o", tempInjectedHevcFile.absolutePath
            )
            val (injectExitCode, injectOutput) = commandRunner.runCommand(injectCmd)
            if (injectExitCode != 0) {
                throw RuntimeException("hdr10plus_tool inject failed with exit code $injectExitCode. Output: $injectOutput")
            }

            // Delete intermediate BL file as early as possible to save disk space
            tempBLFile.delete()

            if (!tempInjectedHevcFile.exists() || tempInjectedHevcFile.length() == 0L) {
                throw RuntimeException("Failed to generate the injected HEVC stream.")
            }

            // ── Step 4: Remux original tracks with clean video using mkvmerge ──────────
            logger.info("Remuxing tracks into clean MKV using mkvmerge ($mkvmergePath)...")
            val remuxCmd = arrayOf(
                mkvmergePath,
                "-o", tempRemuxFile.absolutePath,
                "--no-video", videoFile.absolutePath,
                tempInjectedHevcFile.absolutePath
            )
            val (remuxExitCode, remuxOutput) = commandRunner.runCommand(remuxCmd)
            if (remuxExitCode != 0 && remuxExitCode != 1) {
                throw RuntimeException("mkvmerge remux failed with exit code $remuxExitCode. Output: $remuxOutput")
            } else if (remuxExitCode == 1) {
                logger.warn("mkvmerge completed with warnings: $remuxOutput")
            }

            if (!tempRemuxFile.exists() || tempRemuxFile.length() == 0L) {
                throw RuntimeException("mkvmerge did not generate a valid remuxed file.")
            }
            val finalOutputFile = OutputPathResolver.moveAtomicallyWithoutOverwrite(
                tempRemuxFile,
                desiredOutputFile
            )

            logger.info("Dolby Vision layer stripped successfully: ${finalOutputFile.name}")
            userNotifier.showInfo(messages.getString("dovi_removido_hdr10plus_preservado_sucesso"))

        } catch (e: Exception) {
            logger.error("Error during Dolby Vision strip and HDR10+ preservation", e)
            throw RuntimeException("Failed to remove Dolby Vision while keeping HDR10+. ${e.message}")
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
