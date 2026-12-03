package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import com.example.model.HolidayDisplayItem
import com.example.model.HolidayTiming
import com.example.model.PortalConstants
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object PortalUtils {
    private val BRASILIA_ZONE: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val TIME_ONLY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val SHORT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val MOJIBAKE_REGEX = Regex("(?:Ã.|Â.|ð.|â.|ï.)")

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(text.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun studentSlug(name: String): String =
        name.trim().lowercase().replace(Regex("\\s+"), "_").replace(".", "")

    fun fixMojibake(value: String): String {
        if (!MOJIBAKE_REGEX.containsMatchIn(value)) return value
        return try {
            val latin1Bytes = value.toByteArray(StandardCharsets.ISO_8859_1)
            String(latin1Bytes, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            value
        }
    }

    fun brasiliaToday(): LocalDate = LocalDate.now(BRASILIA_ZONE)

    fun formatBrasiliaNow(): String =
        ZonedDateTime.now(BRASILIA_ZONE).format(DATE_TIME_FORMATTER)

    fun formatBrasiliaTimeOnly(epochMillis: Long): String {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(BRASILIA_ZONE)
        return zdt.format(TIME_ONLY_FORMATTER)
    }

    fun formatBrasiliaShortTime(epochMillis: Long): String {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(BRASILIA_ZONE)
        val today = brasiliaToday()
        return if (zdt.toLocalDate() == today) {
            zdt.format(TIME_ONLY_FORMATTER)
        } else {
            zdt.format(SHORT_DATE_FORMATTER)
        }
    }

    fun evaluateHolidays(today: LocalDate = brasiliaToday()): List<HolidayDisplayItem> {
        var firstUpcomingFound = false
        return PortalConstants.FERIADOS_VITORIA_PE.map { def ->
            val holidayDate = LocalDate.parse(def.data, DATE_FORMATTER)
            val diffDays = ChronoUnit.DAYS.between(holidayDate, today) // positive if passed, negative if future
            val timing = when {
                diffDays > 0L -> HolidayTiming.PASSED
                diffDays == 0L -> HolidayTiming.TODAY
                !firstUpcomingFound -> {
                    firstUpcomingFound = true
                    HolidayTiming.NEXT_UPCOMING
                }
                else -> HolidayTiming.UPCOMING
            }
            HolidayDisplayItem(
                nome = def.nome,
                data = def.data,
                observacao = def.observacao,
                timing = timing,
                diffDays = kotlin.math.abs(diffDays)
            )
        }
    }

    fun compressAndSaveImage(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int,
        quality: Int,
        destinationFile: File
    ): Result<String> = runCatching {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: error("Não foi possível ler a imagem selecionada.")

        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) {
            error("Arquivo de imagem inválido.")
        }

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimension * 2 || (origH / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Falha ao processar a imagem.")

        val scaled = scaleBitmapIfNeeded(decoded, maxDimension)
        destinationFile.parentFile?.mkdirs()
        FileOutputStream(destinationFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        if (scaled !== decoded) {
            scaled.recycle()
        }
        decoded.recycle()
        destinationFile.absolutePath
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun playSuccessTone() {
        runCatching {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 50)
            toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 180)
        }
    }
}
