package com.hmashik.nexacloud.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImgbbUploadService @Inject constructor() {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    suspend fun uploadImage(
        imageFile: File,
        apiKey: String,
        name: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "ImgBB API key is not configured." }
            require(imageFile.exists() && imageFile.isFile && imageFile.length() > 0L) {
                "Selected image file is missing or empty."
            }
            require(imageFile.length() <= MAX_IMGBB_BYTES) {
                "Image exceeds 32 MB ImgBB limit."
            }

            val encoded = Base64.encodeToString(imageFile.readBytes(), Base64.NO_WRAP)
            val bodyBuilder = FormBody.Builder()
                .add("key", cleanKey)
                .add("image", encoded)
            if (!name.isNullOrBlank()) {
                bodyBuilder.add("name", name.trim())
            }

            val request = Request.Builder()
                .url("https://api.imgbb.com/1/upload")
                .post(bodyBuilder.build())
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(
                        parsedMsg?.takeIf { it.isNotBlank() }
                            ?: "ImgBB upload failed (${response.code})"
                    )
                }
                val json = JSONObject(rawBody)
                val success = json.optBoolean("success", false)
                val data = json.optJSONObject("data")
                val url = data?.optString("display_url")
                    ?.takeIf { it.isNotBlank() }
                    ?: data?.optString("url").orEmpty()
                if (!success || url.isBlank()) {
                    throw IllegalStateException("ImgBB response missing uploaded image URL.")
                }
                url
            }
        }
    }

    companion object {
        private const val MAX_IMGBB_BYTES = 32L * 1024L * 1024L
    }
}
