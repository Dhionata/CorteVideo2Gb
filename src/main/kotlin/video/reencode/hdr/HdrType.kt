package video.reencode.hdr

enum class HdrType {
    SDR,        // Standard Dynamic Range
    HDR10,      // HDR com metadados estáticos
    HDR10_PLUS, // HDR com metadados dinâmicos HDR10+
    DOLBY_VISION, // Dolby Vision (com ou sem base layer HDR10/+)
    HLG, // Hybrid Log-Gamma
}
