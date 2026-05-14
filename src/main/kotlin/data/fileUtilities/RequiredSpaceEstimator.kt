package data.fileUtilities

import java.io.File
import kotlin.math.ceil

object RequiredSpaceEstimator {
    fun cut(files: Collection<File>): Long = scaledSize(files, 2.0)

    fun merge(firstSelection: Collection<File>, secondSelection: Collection<File>): Long =
        scaledSize(firstSelection + secondSelection, 1.0)

    fun join(files: Collection<File>): Long = scaledSize(files, 3.0)

    fun subtitle(videoFile: File, subtitleFile: File): Long =
        scaledSize(listOf(videoFile), 2.0) + subtitleFile.length()

    fun audioAdjustment(files: Collection<File>): Long = scaledSize(files, 2.0)

    fun recode(files: Collection<File>): Long = scaledSize(files, 2.0)

    fun convertToMp4(files: Collection<File>): Long = scaledSize(files, 2.0)

    fun hdrConversion(files: Collection<File>): Long = scaledSize(files, 2.5)

    private fun scaledSize(files: Collection<File>, multiplier: Double): Long {
        val totalBytes = files.sumOf(File::length)
        return ceil(totalBytes * multiplier).toLong()
    }
}
