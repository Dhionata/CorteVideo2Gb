package data.command

import data.segment.TimeCalculator
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import ui.progress.Progress
import ui.progress.ProgressFrame
import java.io.File
import java.io.IOException
import java.util.logging.Logger

class CommandRunnerDefault : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
        streamTime: Double,
        timeCalculator: TimeCalculator,
        notifier: UserNotifier?,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

        val workingDir = findInputDirectorySimplified(command)

        val processBuilder = ProcessBuilder(*command)

        if (workingDir != null) {
            logger.info("Definindo diretório de trabalho do ProcessBuilder para: ${workingDir.path}")
            processBuilder.directory(workingDir)
        } else {
            logger.warning("Não foi possível determinar o diretório de entrada a partir do comando. Usando fallback ou padrão.")
            try {
                val executableFile = File(command[0])
                if (executableFile.parentFile != null && executableFile.parentFile.isDirectory) {
                    logger.info("Usando diretório do executável como fallback: ${executableFile.parentFile.path}")
                    processBuilder.directory(executableFile.parentFile)
                } else {
                    logger.warning("Diretório do executável não encontrado/inválido. Usando diretório padrão do ProcessBuilder.")
                }
            } catch (e: Exception) {
                logger.warning("Erro ao obter diretório do executável. Usando diretório padrão do ProcessBuilder.\nexception: ${e.message}")
            }
        }

        processBuilder.redirectErrorStream(true)

        val process: Process
        try {
            process = processBuilder.start()
        } catch (e: IOException) {
            logger.severe("Falha ao iniciar o processo: ${e.message}")
            throw RuntimeException("Falha ao iniciar o processo: ${e.message}", e)
        }

        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JOptionPaneUserNotifier")

            var totalDuration = streamTime

            val progressFrame: Progress = ProgressFrame(process)

            val inputAndErrorStreamBuffered = process.inputStream.bufferedReader()
            val outputStringBuilder = StringBuilder()

            try {
                inputAndErrorStreamBuffered.forEachLine { line ->
                    outputStringBuilder.append(line).append("\n")

                    if (totalDuration == 0.0) {
                        val durationRegex = """(?:Duration:|"DURATION":)\s*([\d:.]+)""".toRegex(RegexOption.IGNORE_CASE)
                        val durationMatch = durationRegex.find(line)?.groupValues?.getOrNull(1)

                        if (durationMatch != null) {
                            totalDuration = timeCalculator.parseTimeToSeconds(durationMatch)
                            logger.info("Total Processing Duration: $totalDuration seconds")
                        }
                    }

                    progressFrame.handleProgressUpdate(line, totalDuration, progressFrame, timeCalculator)
                }
            } finally {
                inputAndErrorStreamBuffered.close()
                progressFrame.close()
            }


            val output = outputStringBuilder.toString().trim()

            val exitCode = process.waitFor()

            logger.info("Output completo:\n$output")

            if (exitCode != 0) {
                logger.warning("Processo falhou com código de saída: $exitCode. Saída combinada acima.")
                throw RuntimeException("Process failed with exit code: $exitCode. Output:\n$output")
            }

            return Pair(exitCode, output)

        } else {

            val output: String
            try {
                output = process.inputStream.bufferedReader().use { it.readText().trim() }
            } catch (e: IOException) {
                logger.severe("Erro ao ler a saída do processo: ${e.message}")
                process.destroyForcibly()
                throw RuntimeException("Erro ao ler a saída do processo", e)
            }

            logger.info("Output:\n$output")

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                logger.warning("Processo falhou com código de saída: $exitCode. Saída combinada acima.")
                throw RuntimeException("Process failed with exit code: $exitCode. Output:\n$output")
            }

            return Pair(exitCode, output)
        }
    }

    /**
     * Função auxiliar robusta para encontrar o diretório de trabalho.
     * (Copie a função findInputDirectorySimplified da resposta anterior aqui
     *  ou certifique-se de que ela está em um local importável/acessível)
     */
    private fun findInputDirectorySimplified(command: Array<String>): File? {
        val potentialFileArgs = command.filterIndexed { index, arg ->
            index > 0 && !arg.startsWith("-")
        }
        return potentialFileArgs.lastOrNull { potentialPath ->
            try {
                val cleanedPath = potentialPath.removeSurrounding("\"")
                File(cleanedPath).isFile
            } catch (e: Exception) {
                logger.warning("Erro ao verificar se o caminho é um arquivo: $potentialPath, erro: ${e.message}")
                false
            }
        }?.let { foundPath ->
            try {
                val cleanedPath = foundPath.removeSurrounding("\"")
                File(cleanedPath).parentFile
            } catch (e: Exception) {
                logger.warning("Erro ao obter diretório pai de '$foundPath': ${e.message}")
                null
            }
        }
    }
}
