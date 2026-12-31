package com.shortsguild.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uploads one user-selected video as PRIVATE using the YouTube Data API resumable-upload
 * session. The OAuth access token is held only in memory by the caller.
 */
object YouTubeUploadClient {
    fun uploadPrivate(
        context: Context,
        accessToken: String,
        videoUri: Uri,
        title: String,
        description: String,
        madeForKids: Boolean
    ): String {
        require(accessToken.isNotBlank()) { "Google authorization is missing." }
        require(title.isNotBlank() && title.length <= 100) { "Enter a title of 1–100 characters." }

        val tempVideo = File.createTempFile("shortsguild-upload-", ".mp4", context.cacheDir)
        try {
            val input = context.contentResolver.openInputStream(videoUri)
                ?: throw IllegalStateException("Could not read the selected video.")
            input.use { source -> tempVideo.outputStream().use { target -> source.copyTo(target) } }
            require(tempVideo.length() > 0L) { "The selected video is empty." }

            val metadata = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", title)
                    put("description", description)
                    put("categoryId", "22")
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", "private")
                    put("selfDeclaredMadeForKids", madeForKids)
                })
            }

            val start = URL("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .openConnection() as HttpURLConnection
            start.requestMethod = "POST"
            start.connectTimeout = 30_000
            start.readTimeout = 30_000
            start.doOutput = true
            start.setRequestProperty("Authorization", "Bearer $accessToken")
            start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            start.setRequestProperty("X-Upload-Content-Type", "video/mp4")
            start.setRequestProperty("X-Upload-Content-Length", tempVideo.length().toString())
            start.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
            val startCode = start.responseCode
            val uploadUrl = start.getHeaderField("Location")
            if (startCode !in 200..299 || uploadUrl.isNullOrBlank()) {
                val detail = (if (startCode >= 400) start.errorStream else start.inputStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                start.disconnect()
                throw IllegalStateException("YouTube could not start the upload (HTTP $startCode): ${detail.take(500)}")
            }
            start.disconnect()

            val transfer = URL(uploadUrl).openConnection() as HttpURLConnection
            transfer.requestMethod = "PUT"
            transfer.connectTimeout = 30_000
            transfer.readTimeout = 120_000
            transfer.doOutput = true
            transfer.setRequestProperty("Authorization", "Bearer $accessToken")
            transfer.setRequestProperty("Content-Type", "video/mp4")
            transfer.setFixedLengthStreamingMode(tempVideo.length())
            tempVideo.inputStream().use { source -> transfer.outputStream.use { target -> source.copyTo(target) } }
            val code = transfer.responseCode
            val response = (if (code in 200..299) transfer.inputStream else transfer.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            transfer.disconnect()
            if (code !in 200..299) {
                throw IllegalStateException("YouTube upload failed (HTTP $code): ${response.take(700)}")
            }
            val id = JSONObject(response).optString("id")
            if (id.isBlank()) throw IllegalStateException("YouTube did not return a video ID.")
            return id
        } finally {
            tempVideo.delete()
        }
    }
}
