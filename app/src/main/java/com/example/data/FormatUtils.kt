package com.example.data

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object FormatUtils {
    val WIB_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val LOCALE_ID = Locale.Builder().setLanguage("id").setRegion("ID").build()

    private fun rupiahFormatter(): NumberFormat =
        NumberFormat.getNumberInstance(LOCALE_ID).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }

    fun formatRupiah(amount: Long, showSign: Boolean = false): String {
        val formatted = rupiahFormatter().format(abs(amount))
        return when {
            amount < 0 -> "-Rp $formatted"
            showSign && amount > 0 -> "+Rp $formatted"
            else -> "Rp $formatted"
        }
    }

    fun formatCompactRupiah(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> String.format(LOCALE_ID, "%sRp%.1fM", sign, absVal / 1_000_000_000.0)
            absVal >= 1_000_000L -> String.format(LOCALE_ID, "%sRp%.1fjt", sign, absVal / 1_000_000.0)
            absVal >= 1_000L -> String.format(LOCALE_ID, "%sRp%.0frb", sign, absVal / 1_000.0)
            else -> "${sign}Rp$absVal"
        }
    }

    fun parseRupiahDigits(raw: String): Long =
        raw.filter { it.isDigit() }.take(12).toLongOrNull() ?: 0L

    fun formatDigitsWithDots(raw: String): String {
        val value = parseRupiahDigits(raw)
        if (value == 0L && raw.isBlank()) return ""
        return rupiahFormatter().format(value)
    }

    private fun sdf(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, LOCALE_ID).apply { timeZone = WIB_TIME_ZONE }

    fun todayDateKeyWib(epochMillis: Long = System.currentTimeMillis()): String =
        sdf("yyyy-MM-dd").format(Date(epochMillis))

    fun monthKeyWib(epochMillis: Long = System.currentTimeMillis()): String =
        sdf("yyyy-MM").format(Date(epochMillis))

    fun yearKeyWib(epochMillis: Long = System.currentTimeMillis()): String =
        sdf("yyyy").format(Date(epochMillis))

    fun formatDateTimeWib(epochMillis: Long): String =
        "${sdf("dd MMM yyyy, HH:mm").format(Date(epochMillis))} WIB"

    fun formatDateWib(epochMillis: Long): String =
        sdf("dd MMM yyyy").format(Date(epochMillis))

    fun formatShortDateFromKey(dateKey: String): String {
        return try {
            val date = sdf("yyyy-MM-dd").parse(dateKey) ?: return dateKey
            sdf("dd MMM").format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatFullDateFromKey(dateKey: String): String {
        return try {
            val date = sdf("yyyy-MM-dd").parse(dateKey) ?: return dateKey
            sdf("dd MMM yyyy").format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatTimeWib(epochMillis: Long): String =
        "${sdf("HH:mm").format(Date(epochMillis))} WIB"

    fun timestampToMillis(ts: Timestamp?, fallbackEpoch: Long = System.currentTimeMillis()): Long =
        ts?.toDate()?.time ?: fallbackEpoch

    fun generateTxNumber(epochMillis: Long = System.currentTimeMillis(), sequenceHint: Int = 1): String {
        val dayPart = sdf("yyyyMMdd").format(Date(epochMillis))
        val seqPart = ((sequenceHint % 9999) + 1).toString().padStart(4, '0')
        val randSuffix = ((epochMillis / 1000) % 100).toString().padStart(2, '0')
        return "F21-$dayPart-$seqPart$randSuffix".take(24)
    }

    fun lastNDaysKeys(days: Int, fromEpoch: Long = System.currentTimeMillis()): List<String> {
        val cal = Calendar.getInstance(WIB_TIME_ZONE)
        cal.timeInMillis = fromEpoch
        val result = mutableListOf<String>()
        for (i in (days - 1) downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -i)
            result.add(sdf("yyyy-MM-dd").format(c.time))
        }
        return result
    }

    fun startOfWeekKeyWib(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(WIB_TIME_ZONE)
        cal.timeInMillis = epochMillis
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return sdf("yyyy-MM-dd").format(cal.time)
    }

    fun normalizeWhatsappPhone(raw: String?): String {
        val digits = raw?.filter { it.isDigit() }.orEmpty()
        return when {
            digits.isBlank() -> ""
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62${digits.drop(1)}"
            else -> "62$digits"
        }
    }

    fun escapeXml(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
