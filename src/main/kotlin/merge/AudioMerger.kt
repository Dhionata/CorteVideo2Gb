package merge

import java.io.File

interface AudioMerger {

    fun merge(
        file1: File,
        file2: File,
    )
}
