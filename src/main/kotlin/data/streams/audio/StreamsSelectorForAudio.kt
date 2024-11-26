package data.streams.audio

import data.streams.Streams
import java.io.File

class StreamsSelectorForAudio(private val streamsSet: Set<Streams>) {

    /**
     * Seleciona extension implementação de Streams com o menor número total de "Unknown" nos streams de áudio
     * para os arquivos fornecidos.
     *
     * @param files Lista de arquivos de mídia extension serem processados.
     * @return A implementação de Streams selecionada.
     */
    fun whichStreams(files: List<File>): Streams {
        val streamsWithUnknownCounts = streamsSet.map { streamsImpl ->
            val totalUnknowns = files.sumOf { file ->
                streamsImpl.getAudioStreams(file).sumOf { streamMap ->
                    SimplifiedAudioStream(streamMap).unknownOrNullCount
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
                        val simplified = SimplifiedAudioStream(it)
                        simplified.title != null && simplified.title!!.isNotBlank()
                    }
                }
            }
            return preferredStream ?: candidateStreams.first()
        }

        return candidateStreams.first()
    }
}
