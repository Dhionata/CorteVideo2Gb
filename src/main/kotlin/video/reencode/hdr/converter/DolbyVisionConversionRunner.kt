package video.reencode.hdr.converter

import data.fileUtilities.FileUtilities
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.userNotifier.UserNotifier
import video.reencode.hdr.HdrType
import video.reencode.hdr.detector.HdrDetector
import video.reencode.hdr.validation.HdrInputValidator
import java.io.File
import java.util.*

/**
 * Runner responsible for executing Dolby Vision to HDR10+ conversion pipelines.
 * Decouples the UI flow and disk space validation from Main.kt.
 */
class DolbyVisionConversionRunner(
    private val hdrDetector: HdrDetector,
    private val fileUtilities: FileUtilities,
    private val inputValidator: HdrInputValidator? = null,
) {
    private val logger = LoggerFactory.getLogger(DolbyVisionConversionRunner::class.java)

    /**
     * Executes the Dolby Vision to HDR10+ conversion on the provided files.
     *
     * @param videoFiles The list of files to process.
     * @param converter The concrete converter instance (e.g., standard or dynamic).
     * @param displayName The name of the process for logging and display purposes.
     * @param userNotifier The service to notify the user.
     * @param messages The resource bundle containing localized strings.
     */
    fun runConversion(
        videoFiles: List<File>,
        converter: DolbyVisionConverter,
        displayName: String,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        try {
            converter.verifyDependencies(userNotifier)

            val totalBytes = videoFiles.sumOf(File::length)
            val requiredOutputSpace = kotlin.math.ceil(totalBytes * converter.outputSpaceMultiplier).toLong()
            val requiredTempSpace = kotlin.math.ceil(totalBytes * converter.tempSpaceMultiplier).toLong()

            if (!fileUtilities.hasEnoughSpace(requiredOutputSpace, videoFiles, requiredTempSpace)) {
                userNotifier.noFreeSpace()
                return
            }

            videoFiles.forEach { file ->
                logger.info("Analyzing file for $displayName: ${file.name}")
                if (inputValidator != null) {
                    try {
                        inputValidator.validate(file, converter.operation)
                    } catch (e: Exception) {
                        logger.warn("HDR input validation failed for ${file.name}: ${e.message}")
                        userNotifier.showError(e.message ?: "Entrada HDR inválida: ${file.name}")
                        return@forEach
                    }
                }

                val hdrType = runCatching { hdrDetector.detectHdrType(file) }
                    .onFailure { logger.warn("Could not confidently detect HDR type for ${file.name}: ${it.message}") }
                    .getOrDefault(HdrType.UNKNOWN)

                if (hdrType != HdrType.DOLBY_VISION && hdrType != HdrType.UNKNOWN) {
                    logger.warn(
                        "File ${file.name} is not Dolby Vision. Found: ${hdrType}. Skipping."
                    )
                    userNotifier.showError(
                        "O arquivo ${file.name} não contém metadados Dolby Vision. Ignorando."
                    )
                } else {
                    try {
                        converter.convert(
                            file,
                            userNotifier,
                            messages
                        )
                    } catch (e: OperationCancelledException) {
                        throw e
                    } catch (e: Exception) {
                        logger.error(
                            "Error converting $displayName for ${file.name}",
                            e
                        )
                        userNotifier.showError(
                            "${messages.getString("erro_converter_dovi")}\n${e.message}"
                        )
                    }
                }
            }
        } catch (e: OperationCancelledException) {
            throw e
        } catch (e: Exception) {
            logger.error("Error in $displayName processing.", e)
            userNotifier.showError(
                "${messages.getString("erro_converter_dovi")}\n${e.message}"
            )
        }
    }
}
