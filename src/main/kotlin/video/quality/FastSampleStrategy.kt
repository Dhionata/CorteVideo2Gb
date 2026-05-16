package video.quality

import java.io.File

/**
 * A decorator for [ComparisonStrategy] that speeds up the quality calculation by sampling
 * frames instead of processing the entire video.
 *
 * It modifies the underlying strategy's FFmpeg filter graph to include a framerate (`fps`)
 * filter, extracting only a subset of frames (e.g., 1 frame every 5 seconds) before applying
 * the quality metric (like VMAF or SSIM).
 *
 * @property baseStrategy The original comparison strategy to be wrapped and accelerated.
 */
class FastSampleStrategy(private val baseStrategy: ComparisonStrategy) : ComparisonStrategy {
    override val displayName: String = "${baseStrategy.displayName} (Fast Sample)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val baseArgs = baseStrategy.buildFfmpegFilterArgs(originalVideo, distortedVideo)
        val modifiedArgs = mutableListOf<String>()
        var skipNext = false

        for (i in baseArgs.indices) {
            if (skipNext) {
                skipNext = false
                continue
            }
            if (baseArgs[i] == "-filter_complex") {
                modifiedArgs.add("-filter_complex")
                val originalFilter = baseArgs[i + 1]

                // Extrair os streams de entrada do filtro original, assumindo que eles começam com [x:v]
                // Isso pode precisar de um parse mais robusto se os filtros originais forem complexos.
                // Mas para o nosso caso de uso atual, geralmente são dois inputs simples no início.
                val parts = originalFilter.split(";", limit = 2)

                if (parts.isNotEmpty()) {
                    val inputPart = parts[0]
                    val streamInputsMatch = Regex("(\\[\\d+:v\\])+").find(inputPart)
                    val inputsString = streamInputsMatch?.value ?: "[0:v][1:v]"
                    val inputs = Regex("\\[\\d+:v\\]").findAll(inputsString).map { it.value }.toList()

                    if (inputs.size >= 2) {
                        val fpsFilter = "fps=1/5" // 1 frame a cada 5 segundos
                        val newFilter = "${inputs[0]}$fpsFilter[fast0];${inputs[1]}$fpsFilter[fast1];" + originalFilter.replace(inputsString, "[fast0][fast1]")
                        modifiedArgs.add(newFilter)
                    } else {
                        modifiedArgs.add(originalFilter) // Fallback se não conseguirmos parsear os inputs
                    }
                } else {
                    modifiedArgs.add(originalFilter)
                }

                skipNext = true
            } else {
                modifiedArgs.add(baseArgs[i])
            }
        }
        return modifiedArgs
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return baseStrategy.parseResult(ffmpegOutput)
    }
}
