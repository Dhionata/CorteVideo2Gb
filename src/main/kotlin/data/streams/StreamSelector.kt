package data.streams

import java.io.File

class StreamSelector(private val streamsSet: Set<Streams>) {

    /**
     * Seleciona a implementação de Streams com o menor número total de "Unknown" nos streams de áudio
     * para os arquivos fornecidos.
     *
     * @param files Lista de arquivos de mídia a serem processados.
     * @return A implementação de Streams selecionada.
     */
    fun whichStreams(files: List<File>): Streams {
        val streamsWithUnknownCounts = streamsSet.map { streamsImpl ->
            val totalUnknowns = files.sumOf { file ->
                streamsImpl.getAudioStreams(file).sumOf { streamMap ->
                    SimplifiedAudioStream().defaultSelectedStream(streamMap).unknownCount
                }
            }
            Pair(streamsImpl, totalUnknowns)
        }
        val minUnknownCount = streamsWithUnknownCounts.minOfOrNull { it.second }

        val candidateStreams = streamsWithUnknownCounts.filter { it.second == minUnknownCount }.map { it.first }

        if (candidateStreams.size > 1) {
            val preferredStream = candidateStreams.find { streamsImpl ->
                files.any { file ->
                    streamsImpl.getAudioStreams(file).any {
                        val simplified = SimplifiedAudioStream().defaultSelectedStream(it)
                        simplified.title != null && simplified.title.isNotBlank()
                    }
                }
            }
            return preferredStream ?: candidateStreams.first()
        }

        return candidateStreams.first()
    }
}
