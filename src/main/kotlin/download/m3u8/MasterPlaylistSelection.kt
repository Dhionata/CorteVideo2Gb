package download.m3u8

/**
 * Result of selecting the highest-quality variant from an HLS master playlist.
 *
 * @property variantUrl Absolute URL of the selected variant media playlist.
 * @property programIndex Zero-based index of the `#EXT-X-STREAM-INF` entry, matching FFmpeg's HLS program ID.
 * @property hasExternalMediaRenditions `true` when the master playlist declares `#EXT-X-MEDIA` rendition groups
 *                                      (such as separate audio or subtitle playlists).
 */
data class MasterPlaylistSelection(
    val variantUrl: String,
    val programIndex: Int,
    val hasExternalMediaRenditions: Boolean,
)
