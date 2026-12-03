package com.example.data.remote

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object VercelBlobUploader {
    fun isConfigured(): Boolean = BuildConfig.VERCEL_BLOB_UPLOAD_URL.isNotBlank()

    suspend fun uploadNoticeImage(imageFile: File): Result<String?> = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.VERCEL_BLOB_UPLOAD_URL.trim()
        if (endpoint.isBlank()) {
            return@withContext Result.success(null)
        }
        runCatching {
            val idToken = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                ?: error("Conecte sua conta Google para enviar imagens para a nuvem.")
            val bytes = imageFile.readBytes()
            val url = URL(endpoint)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "image/jpeg")
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("X-File-Name", imageFile.name)
            }
            try {
                connection.outputStream.use { out ->
                    out.write(bytes)
                }
                val code = connection.responseCode
                val body = if (code in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    val err = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    error("Falha ao enviar imagem para o Vercel Blob ($code): $err")
                }
                val parsedUrl = JSONObject(body).optString("url", "").trim()
                require(parsedUrl.startsWith("https://")) {
                    "Resposta inválida do servidor de imagens."
                }
                parsedUrl
            } finally {
                connection.disconnect()
            }
        }
    }
}
