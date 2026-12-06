package ui

/**
 * Enumeration of available operations presented in the main menu.
 *
 * Each option corresponds to a specific video/audio processing feature in the application.
 *
 * @property id The unique integer identifier for the menu option.
 */
enum class MenuOption(val id: Int) {
    CUT(0),
    MERGE(1),
    JOIN(2),
    SUBTITLE(3),
    AUDIO_ADJUSTMENT(4),
    RECODE(5),
    CHANGE_EXTENSION(6),
    QUALITY_CALCULATION(7),
    CONVERT_TO_MP4(8),
    DOVI_TO_HDR10PLUS(9),
    DOVI_TO_HDR10PLUS_DYNAMIC(10),
    REMOVE_DOVI_KEEP_HDR10PLUS(11),
    DOWNLOAD_M3U8(12);

    companion object {
        fun fromId(id: Int): MenuOption? = entries.find { it.id == id }
    }
}
