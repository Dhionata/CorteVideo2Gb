package ui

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
    DOVI_TO_HDR10PLUS_DYNAMIC(10);

    companion object {
        fun fromId(id: Int): MenuOption? = entries.find { it.id == id }
    }
}
