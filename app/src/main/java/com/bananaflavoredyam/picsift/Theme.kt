package com.bananaflavoredyam.picsift

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Forest = Color(0xFF2F5D50)
val Cream = Color(0xFFF7F4EE)
val Ink = Color(0xFF1D1F1E)
val DiscardRed = Color(0xFFE0614A)
val KeepGreen = Color(0xFF3E9B6E)
val DeckDark = Color(0xFF121413)
val Sun = Color(0xFFFFD166)

private val PicSiftColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBE3),
    onPrimaryContainer = Color(0xFF10291F),
    secondary = Color(0xFFE8836B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEBE3),
    onSecondaryContainer = Color(0xFF10291F),
    tertiary = Color(0xFFE8836B),
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Color(0xFFECE7DD),
    onSurfaceVariant = Color(0xFF5A5F5C),
    surfaceTint = Forest,
    outline = Color(0xFF8A908C),
    outlineVariant = Color(0xFFD8D2C7),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE9E5DD),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF9F5),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFF0ECE4),
    surfaceContainerHighest = Color(0xFFECE7DD),
)

@Composable
fun PicSiftTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PicSiftColors, content = content)
}

// ---- 표시 형식 ----

fun formatBytes(bytes: Long): String {
    val b = bytes.coerceAtLeast(0L)
    return when {
        b >= 1L shl 30 -> String.format(Locale.US, "%.2fGB", b / (1L shl 30).toDouble())
        b >= 1L shl 20 -> String.format(Locale.US, "%.1fMB", b / (1L shl 20).toDouble())
        b >= 1L shl 10 -> String.format(Locale.US, "%.0fKB", b / 1024.0)
        else -> "${b}B"
    }
}

fun formatPercent(part: Long, whole: Long): String {
    if (whole <= 0L || part <= 0L) return "0%"
    val p = part * 100.0 / whole
    return if (p < 0.1) "0.1% 미만" else String.format(Locale.US, "%.1f%%", p)
}

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")

fun formatDate(millis: Long): String =
    if (millis <= 0L) "날짜 없음"
    else Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormatter)

fun formatEpochDay(day: Long): String = LocalDate.ofEpochDay(day).format(dateFormatter)

/** 자주 보이는 폴더 이름은 한국어로 */
fun folderLabel(name: String): String = when (name.lowercase(Locale.ROOT)) {
    "camera" -> "카메라"
    "screenshots" -> "스크린샷"
    "download", "downloads" -> "다운로드"
    "screen recordings", "screenrecorder", "screen recorder" -> "화면 녹화"
    "kakaotalk" -> "카카오톡"
    "instagram" -> "인스타그램"
    else -> name
}
