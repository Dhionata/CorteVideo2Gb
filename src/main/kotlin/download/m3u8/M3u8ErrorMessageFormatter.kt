package download.m3u8

import java.text.MessageFormat
import java.util.*

/**
 * Formats [M3u8DownloadException] instances into clear, localized user-facing error messages.
 */
class M3u8ErrorMessageFormatter {
    /**
     * Returns a localized explanation describing why [exception] occurred.
     */
    fun format(exception: M3u8DownloadException, messages: ResourceBundle): String {
        return when (exception.failure) {
            M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST ->
                messages.getString("m3u8_erro_url_segmento")

            M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST ->
                messages.getString("m3u8_erro_pagina_html")

            M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST ->
                messages.getString("m3u8_erro_nao_eh_playlist")

            M3u8InspectionFailure.HTTP_ERROR ->
                MessageFormat.format(
                    messages.getString("m3u8_erro_http"),
                    exception.httpStatusCode ?: 0
                )

            M3u8InspectionFailure.YT_DLP_FAILED ->
                messages.getString("m3u8_erro_ytdlp")
        }
    }
}
