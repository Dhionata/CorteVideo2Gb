package merge

import java.io.File
import kotlin.test.Test

class AudioMergerTest {

    private val audioMerger: AudioMerger = FfprobeAudioMerger()
    private val file1: File = File("\"D:\\Donnie.Darko.(rezhisorskaja.versija).2001.x264.BDRip.1080p.mkv\"")
    private val file2: File =
        File("\"D:\\Donnie Darko 2001 (720p) DUBLADO WWW.BLUDV.COM\\Donnie.Darko.2001.720p.BluRay.x264.DUBLADO-WWW.BLUDV.COM.mp4\"")

    @Test
    fun testMerge() {
        audioMerger.merge(file1, file2)

    }
}
