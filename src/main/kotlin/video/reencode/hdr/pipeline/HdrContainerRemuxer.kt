package video.reencode.hdr.pipeline

import data.command.CommandRunner
import video.reencode.hdr.validation.HdrContainer
import video.reencode.hdr.validation.HdrInputInfo
import java.io.File

/** Remuxes a transformed HEVC stream while retaining compatible source tracks and timing. */
class HdrContainerRemuxer(
    commandRunner: CommandRunner,
) {
    private val executor = HdrCommandExecutor(commandRunner)

    fun remux(source: File, transformedHevc: File, inputInfo: HdrInputInfo, destination: File) {
        val command = buildList {
            addAll(
                listOf(
                    "ffmpeg",
                    "-hide_banner",
                    "-loglevel",
                    "error",
                    "-y",
                    "-fflags",
                    "+genpts",
                    "-f",
                    "hevc",
                    "-r",
                    inputInfo.frameRate,
                    "-i",
                    transformedHevc.absolutePath,
                    "-i",
                    source.absolutePath,
                    "-map",
                    "0:v:0",
                    "-map",
                    "1:a?",
                    "-map",
                    "1:s?",
                )
            )

            if (inputInfo.container == HdrContainer.MATROSKA) {
                addAll(listOf("-map", "1:d?", "-map", "1:t?"))
            }

            addAll(
                listOf(
                    "-map_metadata",
                    "1",
                    "-map_chapters",
                    "1",
                    "-c",
                    "copy",
                )
            )

            if (inputInfo.container == HdrContainer.MP4) {
                addAll(listOf("-tag:v", "hvc1", "-movflags", "+faststart"))
            }

            add(destination.absolutePath)
        }

        executor.run(command)
        check(destination.isFile && destination.length() > 0L) {
            "O remux HDR não gerou uma saída válida."
        }
    }
}
